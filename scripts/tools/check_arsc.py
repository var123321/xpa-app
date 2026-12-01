import os

p = r"app\build\intermediates\merged_res\slionsFullAgentDebug\mergeSlionsFullAgentDebugResources"
files = os.listdir(p)
arsc = [f for f in files if "arsc" in f or "values" in f]
print(f"arsc/values files: {arsc}")
