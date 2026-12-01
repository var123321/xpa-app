log_file = r"C:\Users\w\.gemini\antigravity\brain\c0207b06-cbd4-4053-9bc8-53bbe91a623d\.system_generated\steps\3071\output.txt"
with open(log_file, "r", encoding="utf-8", errors="replace") as f:
    text = f.read()

idx = text.find("processSlionsFullAgentDebugResources")
if idx != -1:
    print(text[max(0, idx-200):idx+1200])
else:
    print("processSlionsFullAgentDebugResources not found")
