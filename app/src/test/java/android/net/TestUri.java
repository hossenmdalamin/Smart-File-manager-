package android.net;

import android.os.Parcel;
import java.util.Collections;
import java.util.List;

/** Test-only concrete Uri stub for JVM unit tests where android.net.Uri.EMPTY is null. */
public final class TestUri extends Uri {
    private static final Uri DUMMY = new TestUri();

    public static Uri dummy() {
        return DUMMY;
    }

    private TestUri() {
        super();
    }

    @Override public Builder buildUpon() { return new Builder(); }
    @Override public String getAuthority() { return ""; }
    @Override public String getEncodedAuthority() { return ""; }
    @Override public String getEncodedFragment() { return ""; }
    @Override public String getEncodedPath() { return ""; }
    @Override public String getEncodedQuery() { return ""; }
    @Override public String getEncodedSchemeSpecificPart() { return ""; }
    @Override public String getEncodedUserInfo() { return ""; }
    @Override public String getFragment() { return ""; }
    @Override public String getHost() { return ""; }
    @Override public String getLastPathSegment() { return ""; }
    @Override public String getPath() { return ""; }
    @Override public List<String> getPathSegments() { return Collections.emptyList(); }
    @Override public int getPort() { return -1; }
    @Override public String getQuery() { return ""; }
    @Override public String getScheme() { return "content"; }
    @Override public String getSchemeSpecificPart() { return ""; }
    @Override public String getUserInfo() { return ""; }
    @Override public boolean isHierarchical() { return true; }
    @Override public boolean isRelative() { return false; }
    @Override public String toString() { return "content://test/file"; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {}
}
