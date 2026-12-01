with open('app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()
print("Lines 190-210:")
for i in range(190, 210):
    print(f'{i+1}: {repr(lines[i])}')
print("\nLines 263-294:")
for i in range(263, 294):
    print(f'{i+1}: {repr(lines[i])}')
print("\nLines 475-535:")
for i in range(475, 535):
    print(f'{i+1}: {repr(lines[i])}')
