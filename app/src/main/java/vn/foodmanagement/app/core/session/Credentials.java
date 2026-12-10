package vn.foodmanagement.app.core.session;

/** Small interface also lets refresh behaviour be verified without Android/Keystore. */
public interface Credentials {
    String access();
    String refresh();
    boolean replaceAccess(String expectedRefresh, String access);
    void expireIf(String expectedRefresh);
}
