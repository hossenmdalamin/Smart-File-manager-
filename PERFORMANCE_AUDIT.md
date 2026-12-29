# Smart File Manager — পারফরম্যান্স অডিট

তারিখ: ২০২৬-১২-২৯
অডিটের ধরন: source-code audit; কাজ শুরুর সময় workspace-এ থাকা OCR পরিবর্তনসহ
অ্যাপ: Kotlin, Jetpack Compose, MediaStore; ন্যূনতম Android API 24

## সারাংশ

অ্যাপের file copy/move, archive, trash, update download এবং প্রধান MediaStore query কাজগুলো ইতিমধ্যে `Dispatchers.IO`-তে চলে। Thumbnail-ও asynchronous এবং LRU cache-এ সীমাবদ্ধ। তাই সব ধীরগতির কারণ একই নয়। কোডে দেখা সবচেয়ে সরাসরি UI freeze হলো Smart Clean scan-এর শুরুতে বড় file list-এর filter ও sort Main thread-এ হওয়া। Search field-এ প্রতিটি query পরিবর্তনে OCR effect চালু হয়; OCR index পুরো image library একবারে, পূর্ণ resolution bitmap দিয়ে পড়ে এবং চলমান indexing-এর একক job বা cancellation checkpoint নেই। File System directory খোলার সময় indexed library-র প্রতিটি entry থেকে একাধিক পূর্ণাঙ্গ lookup map আবার তৈরি হয়।

এই audit source থেকে নিশ্চিত execution path এবং পুনরাবৃত্ত কাজ নথিভুক্ত করেছে। এখানে কোনো বাস্তব ফোনে frame-time, startup duration, RAM peak বা battery trace নেওয়া যায়নি; তাই device-level উন্নতির সংখ্যা এই নথিতে দাবি করা হয়নি।

## স্থাপত্য ও ভালো দিক

- একটি `MainActivity` থেকে Compose screen-গুলো চালু হয়; `MediaRepository`, `AppMediaRepository` এবং file-operation manager-গুলো data access ও কাজ সামলায়।
- MediaStore query, filesystem listing, checksums, ZIP, trash, update download, viewer bitmap/PDF load এবং thumbnail load প্রধানত IO dispatcher-এ আছে। UI-তে file/folder sort-এর মূল repository helper-ও `Dispatchers.Default` ব্যবহার করে।
- thumbnail cache memory-এর সর্বোচ্চ ১/৮ অথবা ২৮ MiB (যেটি ছোট), এবং decode concurrency চারটিতে সীমিত।
- Lazy list/grid-এ file ও folder-এর stable key আছে। Text viewer content 512 KiB-তে সীমিত।
- কোডে নিয়মিত/periodic background worker পাওয়া যায়নি; updater ব্যবহারকারী নিজে চালায়।

## পরিবর্তনের আগের bottleneck ও ঝুঁকি

### 1. Smart Clean-এর প্রথম ধাপ Main thread-এ চলে — উচ্চ অগ্রাধিকার

`MainActivity.runCleanScan()` lifecycle coroutine থেকে `CleanAnalyzer.runFullScan()` ডাকে। `runFullScan()`-এর প্রথম suspension point-এর আগে `findLargeFiles`, `findOldScreenshots`, `findSentMedia` এবং `findOldApks` সরাসরি চলে। প্রতিটি helper পুরো file list filter করে এবং ফল sort করে। ফলে কয়েক হাজার entry থাকলে এই অংশ Main dispatcher-এ UI frame আটকে দিতে পারে। পরের duplicate, blur এবং folder scan-গুলো dispatcher বদলায়।

### 2. OCR search query typing-এর সঙ্গে পুরো image-library indexing যুক্ত — উচ্চ অগ্রাধিকার

`MediaPickerScreen`-এর effect `searchQuery` ও `allFiles`-এর প্রতিটি পরিবর্তনে চালু হয়। Debounce নেই। প্রথম nonblank query-তে সব image `BitmapFactory.decodeFile()` দিয়ে পূর্ণ resolution-এ decode করে এবং Tesseract চালায়। `ImageContentSearch.ensureIndexed()`-এ mutex বা shared in-flight job নেই; দ্রুত query বদলে effect cancel হলে OCR loop নিজে cancellation পরীক্ষা করে না, এবং অসমাপ্ত index facade-এ সংরক্ষিত হয় না। এতে typing-এর সময় CPU, disk read, native OCR work ও peak memory বাড়তে এবং একই image পুনরায় OCR চালাতে পারে।

প্রাথমিক audit-এর সময় workspace-এ থাকা আগের OCR পরিবর্তনে OCR `Dispatchers.IO`-তে সরানো হয়েছিল এবং decoded bitmap recycle করা হচ্ছিল। এই কাজের আগে full-resolution decode, query debounce, resumable index, concurrent request control এবং Tesseract native cleanup অনুপস্থিত ছিল; সেগুলো এই পরিবর্তন-সেটে যোগ হয়েছে।

### 3. File System navigation-এ প্রতিবার পূর্ণ-library map — উচ্চ অগ্রাধিকার

`MediaRepository.loadDirectoryListing()` প্রতিটি directory open-এ সব indexed file ঘুরে `indexedByAbs` ও `coverByPrefix` map তৈরি করে, যদিও UI শুধু ওই directory-র সরাসরি child দেখায়। বড় library-তে প্রতিটি navigation-এ O(N) scan ও অতিরিক্ত O(N) map allocation হয়। All Files Access না থাকলে virtual tree-ও আবার পুরো তালিকা scan করে; hidden-file পরীক্ষা করতে path split-ও প্রতি item-এ হয়।

### 4. App Media পুনর্গঠন ও সরাসরি storage scan বারবার — মাঝারি/উচ্চ অগ্রাধিকার

প্রতিটি `reloadAll()`-এ indexed list থেকে নতুন `byPath` map ও App Media group তৈরি হয়। All Files Access থাকলে `Android/media`-এর প্রতিটি package directory পুনরায় walk হয়; প্রতি root-এর scan limit ৪,০০০ file, এবং statuses দেখালে আরও legacy status path scan হয়। File operation-এর সফলতার পরে reload callback থাকায় ছোট operation-ও বৃহৎ MediaStore reload এবং App Media rebuild ঘটাতে পারে। এটি startup/reload latency ও storage I/O বাড়ায়।

`reloadAll()`-এর coroutine-এ `try/finally` নেই; query/group build exception হলে `isLoading` true থেকে যেতে পারে। `onResume()`-এ `allFiles.isEmpty()` reload trigger হওয়ায় সত্যিই খালি library হলে resume-এ একই load বারবার হবে।

### 5. কিছু Compose filtering/sorting Main thread-এ — মাঝারি অগ্রাধিকার

- `AppMediaScreen`-এর group search ও selected-group file filter/sort `remember {}`-এর মধ্যে চলে; এগুলো Compose caller thread, অর্থাৎ Main-এ চলে।
- `MediaPickerScreen`-এর File System subfolder ও file filtering/sorting-ও `remember {}`-এ Main-এ চলে।
- File row/grid cell প্রতি `selectedKeys.indexOf(item.key)` করা হয়। বড় selection-এ প্রতিটি দৃশ্যমান cell-এর জন্য linear lookup পুনরাবৃত্ত হয়।
- `fileByKey` প্রতিবার সংশ্লিষ্ট dataset identity বদলালে সব MediaStore files, filesystem listing এবং App Media files দিয়ে পূর্ণ map বানায়, যদিও map-টি মূলত নির্বাচিত file resolve করার কাজে লাগে।

মূল Files/Folders filter repository helper ইতিমধ্যে background dispatcher ব্যবহার করে; পরিবর্তন সেই ভালো path বজায় রেখে বাকি Main-thread filtering সরাবে।

### 6. Smart Clean duplicate ও blurry scan-এ disk/bitmap খরচ — মাঝারি অগ্রাধিকার

- duplicate detector size group থেকে সর্বোচ্চ ৬০০টি readable file-এর সম্পূর্ণ SHA-256 পড়ে। বড় video/archive থাকলে একই scan-এ ব্যাপক storage read হতে পারে। Cancellation checkpoint আছে, কিন্তু candidate কমানোর sampled precheck নেই।
- blurry scan `Dispatchers.Default`-এ চলে, কিন্তু প্রতি candidate-এ resolver/file read ও thumbnail decode-ও সেখানেই করা হয়। scaled bitmap recycle হয়, কিন্তু source thumbnail recycle হয় না যখন scaled copy তৈরি হয়; পরে GC হওয়া পর্যন্ত bitmap memory ধরে রাখতে পারে।

### 7. সীমিত বা কম-ঝুঁকির পর্যবেক্ষণ

- thumbnail cache bounded এবং decode parallelism সীমিত—ভালো baseline। তবে একই key-র simultaneous request-এ cache-এ insert হওয়ার আগে duplicate decode হতে পারে।
- App icon/label cache unbounded mutable map; সাধারণ install count-এ প্রভাব সীমিত হওয়ার কথা, কিন্তু icon cache-টি LRU নয় এবং load coroutine-গুলো একই map বদলায়।
- viewer image/PDF পড়া IO-তে দেখা গেছে; video/audio player lifecycle UI composable-এ থাকে, তবে `DisposableEffect`/cleanup আছে কি না আলাদা device leak trace দিয়ে নিশ্চিত করা দরকার।
- `reloadAll()` sequentially MediaStore load, storage-volume detect, App Media build করে। এগুলো UI thread block করে না, কিন্তু প্রথম screen-এর সম্পূর্ণ data-ready সময় বাড়ায়।

## এই পরিবর্তন-সেটে অগ্রাধিকার

1. Smart Clean-এর synchronous list filtering/sorting `Dispatchers.Default`-এ নেওয়া; metadata চার pass-এর বদলে এক pass-এ filter করা; thumbnail read IO ও pixel analysis CPU dispatcher-এ ভাগ করা এবং bitmap recycle করা।
2. OCR query debounce করা; image list একবার background-এ প্রস্তুত করা; index-কে resumable ও synchronized করা; image bounds দেখে OCR-এর উপযোগী সর্বোচ্চ decode size নেওয়া; Tesseract `recycle()`-এর মাধ্যমে native resource ছাড়া।
3. File System ও App Media-র query-dependent filtering/sorting Main thread থেকে সরানো; selection lookup O(1) map access করা; selected file resolution-এর temporary map-কে selection size-এ সীমিত করা।
4. `loadDirectoryListing()`-এর per-navigation map-গুলোকে বর্তমান directory child-এ সীমিত করা; virtual tree path-এ map না বানানো; hidden path check-এ প্রতি file-এর `split()` allocation বাদ দেওয়া। Directory-র lookup-এ O(N) scan এখনো থাকতে পারে।
5. reload exception/loading-state পরিষ্কার করা এবং খালি library-তে অকারণ resume reload বন্ধ করা। App icon cache-কে ২ MiB, label cache-কে ২৫৬ item-এ সীমিত করা। Android/media এবং hidden status scan coverage বজায় রাখা।
6. Duplicate detection-এ প্রথমে সর্বোচ্চ ১২ KiB sample fingerprint নেওয়া, তারপর fingerprint মেলা candidate-গুলোতেই full SHA-256 চালানো; exact hash এখনো final verification। বড় synthetic list ও fingerprint collision case-এর test যোগ করা। Device-independent strict time limit ব্যবহার করা হয়নি।

## বাস্তবায়িত পরিবর্তন

- উপরের অগ্রাধিকারগুলো code-এ প্রয়োগ করা হয়েছে; আগের audit finding-গুলো baseline-এ দেখা code path বর্ণনা করে।
- Smart Clean-এর ১২,০০০-file stress test, hidden path filtering test, OCR sample-size test এবং sampled-but-different file full-hash test যোগ হয়েছে।
- প্রথম baseline test run code change-এর আগে সফল হয়েছিল। Post-change verification-এর সর্বশেষ ফল নিচে যোগ হবে।

## যাচাই অবস্থা

- Source audit সম্পন্ন; code change শুরু হওয়ার আগেই এই নথি তৈরি করা হয়েছে।
- Baseline `testDebugUnitTest` সফল: ২৬টি Gradle task, ১৩ মিনিট ১ সেকেন্ড; কোনো test failure নেই।
- Post-change `testDebugUnitTest` সফল; ১২,০০০-file, OCR sample-size, hidden-path ও duplicate-sample test-সহ। সর্বশেষ tests+lint run-এর ৩৫টি Gradle task সফল হয়েছে।
- `lintDebug` সফল: সর্বশেষ full run ২১ মিনিট ৪৩ সেকেন্ড; ০ error, ৪৩ warning ও ৭ hint। Changed source-এর warning-গুলো আগে থেকে থাকা API/bitmap helper line-এ; new optimization code-এ lint finding নেই।
- সর্বশেষ `assembleRelease` সফল: ৫ মিনিট ২৫ সেকেন্ড, offline ও এক worker-এ। একসঙ্গে lint+release চালালে default 512 MiB Gradle heap-এ D8 OOM হয়েছিল; কাজ আলাদা করে চালিয়ে build সফল হয়েছে। Full debug lint চলেছে; শুধু অতিরিক্ত `lintVitalAnalyzeRelease` বাদ ছিল। কোনো স্থায়ী Gradle heap বৃদ্ধি করা হয়নি।
- পাঁচটি release APK-এর signature যাচাই হয়েছে; সবগুলোর signer SHA-256 `3ca83cbcb529d5793e98530b886f8ab666c76b2a67478c06a1e092a9d0819c14`-এর সঙ্গে মেলে। APK checksum list ও প্রত্যেক APK-এর `.sha256` file verify হয়েছে।
- Device profiler/Perfetto trace নেই; তাই frame-time, startup seconds, RAM peak বা battery improvement-এর device-level সংখ্যা এখানে দাবি করা হয়নি।
