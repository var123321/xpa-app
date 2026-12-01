with open(r"app\build\intermediates\merged_manifests\slionsFullAgentDebug\processSlionsFullAgentDebugManifest\AndroidManifest.xml", "r", encoding="utf-8") as f:
    text = f.read()

idx = text.find("androidx.startup.InitializationProvider")
if idx != -1:
    print(text[idx-50:idx+800])
