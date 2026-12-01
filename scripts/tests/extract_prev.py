import json
import os

transcript_path = r'C:\Users\w\.gemini\antigravity\brain\adeed3bc-14ae-4d26-837c-897f24ffe968\.system_generated\logs\transcript_full.jsonl'
with open(transcript_path, 'r', encoding='utf-8') as f:
    for line in f:
        if '"step_index":6861' in line:
            d = json.loads(line)
            for tc in d.get('tool_calls', []):
                if 'HomeScreen.kt' in tc.get('args', {}).get('Path', ''):
                    content = tc['args']['Content']
                    with open('HomeScreen_prev.kt', 'w', encoding='utf-8') as out:
                        out.write(content)
                    print('Successfully wrote HomeScreen_prev.kt, size =', len(content))
                    break
