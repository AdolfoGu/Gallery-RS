package io.galleryrs.app;
final class NativeCore {
    static { System.loadLibrary("gallery_core"); }
    static native String catalog(String input, String query);
    static native String indexMissing(String live, String cached);
    private NativeCore() {}
}
