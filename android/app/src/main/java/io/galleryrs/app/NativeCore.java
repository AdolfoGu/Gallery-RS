package io.galleryrs.app;
final class NativeCore {
    static { System.loadLibrary("gallery_core"); }
    static native String catalog(String input, String query);
    static native String indexMissing(String live, String cached);
    static native long openCatalog(String input,String query);
    static native long openPreparedCatalog(String input);
    static native long queryPreparedCatalog(long handle,String query);
    static native String catalogHeader(long handle);
    static native String catalogPage(long handle,int offset,int limit);
    static native void closeCatalog(long handle);
    private NativeCore() {}
}
