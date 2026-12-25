package com.alamin.smartmediapicker

import android.content.Context
import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

object SafeFolderManager {
    private const val PREFS_NAME = "smart_file_manager_vault"
    private const val KEY_PIN_HASH = "pin_sha256"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_ENTRIES = "vault_entries_json"
    private const val VAULT_DIR = "safe_vault"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun vaultDir(context: Context): File = File(context.filesDir, VAULT_DIR).apply { mkdirs() }

    fun hasPin(context: Context): Boolean = !prefs(context).getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setPin(context: Context, pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = saltBytes.joinToString("") { "%02x".format(it) }
        val hash = sha256("$salt:$pin")
        prefs(context).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val salt = p.getString(KEY_PIN_SALT, null) ?: return false
        val savedHash = p.getString(KEY_PIN_HASH, null) ?: return false
        return sha256("$salt:$pin") == savedHash
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_PIN_HASH).remove(KEY_PIN_SALT).apply()
        AppPrefs.saveBiometricEnabled(context, false)
    }

    fun isBiometricAvailable(context: Context): Boolean {
        val bm = BiometricManager.from(context)
        val status = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Safe Folder",
        subtitle: String = "Use your fingerprint or face to open the vault",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    onError(errString.toString())
                }
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    fun loadEntries(context: Context): List<SafeVaultEntry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val stored = obj.optString("storedPath", "")
                    if (stored.isBlank() || !File(stored).exists()) continue
                    add(
                        SafeVaultEntry(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            storedPath = stored,
                            originalName = obj.optString("originalName", "file"),
                            originalPath = obj.optString("originalPath", ""),
                            mimeType = obj.optString("mimeType", "*/*"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            addedAtMs = obj.optLong("addedAtMs", 0L),
                        )
                    )
                }
            }.sortedByDescending { it.addedAtMs }
        }.getOrDefault(emptyList())
    }

    private fun saveEntries(context: Context, entries: List<SafeVaultEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("storedPath", e.storedPath)
            obj.put("originalName", e.originalName)
            obj.put("originalPath", e.originalPath)
            obj.put("mimeType", e.mimeType)
            obj.put("sizeBytes", e.sizeBytes)
            obj.put("addedAtMs", e.addedAtMs)
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    /** Copies a file safely into the private app vault (leaves the original untouched for safety). */
    suspend fun addCopyToVault(context: Context, item: FileEntry): Result<SafeVaultEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val id = UUID.randomUUID().toString()
            val outFile = File(vaultDir(context), "${id}_${item.name}")
            val srcUri = if (item.uri.scheme == "content") item.uri else Uri.fromFile(File(item.absolutePath))
            context.contentResolver.openInputStream(srcUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: throw IllegalStateException("Could not read file")

            val entry = SafeVaultEntry(
                id = id,
                storedPath = outFile.absolutePath,
                originalName = item.name,
                originalPath = item.absolutePath,
                mimeType = item.mimeType.ifBlank { "*/*" },
                sizeBytes = outFile.length(),
                addedAtMs = System.currentTimeMillis(),
            )
            val list = loadEntries(context).toMutableList()
            list += entry
            saveEntries(context, list)
            entry
        }
    }

    suspend fun exportFromVault(context: Context, entry: SafeVaultEntry): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(entry.storedPath)
            check(src.exists()) { "Vault file is missing" }
            val destParent = File(entry.originalPath).parentFile?.takeIf { it.exists() || it.mkdirs() }
                ?: File(MediaRepository.storageRoot, "Download").apply { mkdirs() }
            val dest = FileOpsManager.uniqueDestinationFile(destParent, entry.originalName)
            FileOpsManager.copySingleFile(src, dest)
            FileOpsManager.scanPaths(context, listOf(dest.absolutePath))
            dest
        }
    }

    suspend fun removeFromVault(context: Context, entry: SafeVaultEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(entry.storedPath)
            if (f.exists()) f.delete()
            saveEntries(context, loadEntries(context).filterNot { it.id == entry.id })
        }
    }

    fun uriForVaultEntry(context: Context, entry: SafeVaultEntry): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.storedPath))
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
