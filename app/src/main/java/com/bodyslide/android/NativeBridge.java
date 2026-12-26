package com.bodyslide.android;
public final class NativeBridge {
  public static final NativeBridge INSTANCE = new NativeBridge();
  private static volatile boolean loaded;
  private NativeBridge() {}
  public boolean ensureLoaded() {
    if (loaded) return true;
    try { System.loadLibrary("bodyslidecore"); loaded = true; } catch (Throwable t) { loaded = false; }
    return loaded;
  }
  public String coreInfo() { return ensureLoaded() ? nativeCoreInfo() : "Native core not loaded."; }
  public String parseSliderSet(String filePath, String setName) {
    return ensureLoaded() ? nativeParseSliderSet(filePath, setName) : "{\"ok\":false,\"error\":\"Native core not loaded\"}";
  }
  public String buildOutfit(String dataRoot, String ospPath, String setName, String outputDir,
      boolean genWeights, String[] sliderNames, float[] bigValues, float[] smallValues) {
    return ensureLoaded() ? nativeBuildOutfit(dataRoot, ospPath, setName, outputDir, genWeights, sliderNames, bigValues, smallValues)
        : "{\"ok\":false,\"error\":\"Native core not loaded\"}";
  }
  public byte[] previewMesh(String dataRoot, String ospPath, String setName, boolean useBig,
      String[] sliderNames, float[] bigValues, float[] smallValues) {
    return ensureLoaded() ? nativePreviewMesh(dataRoot, ospPath, setName, useBig, sliderNames, bigValues, smallValues) : null;
  }
  private static native String nativeCoreInfo();
  private static native byte[] nativePreviewMesh(String dataRoot, String ospPath, String setName,
      boolean useBig, String[] sliderNames, float[] bigValues, float[] smallValues);
  private static native String nativeParseSliderSet(String filePath, String setName);
  private static native String nativeInspectNif(String filePath);
  private static native String nativeBuildOutfit(String dataRoot, String ospPath, String setName, String outputDir,
      boolean genWeights, String[] sliderNames, float[] bigValues, float[] smallValues);
  private static native String nativeBuildPlan(String projectPath, String outputPath, String outfitName, String presetName, String sliderValuesJson);
}
