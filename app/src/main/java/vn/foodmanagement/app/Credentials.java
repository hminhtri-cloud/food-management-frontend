package vn.foodmanagement.app;

/** Small interface also lets refresh behaviour be verified without Android/Keystore. */
public interface Credentials {
    String access();
    String refresh();
    boolean replaceAccess(String expectedRefresh, String access);
    void expireIf(String expectedRefresh);
}
