with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

rule = """
            if (details.requested.group == 'org.jetbrains.kotlin' && details.requested.name.startsWith('kotlin-stdlib')) {
                details.useVersion '2.4.20'
            }
"""

if "kotlin-stdlib" not in text:
    text = text.replace("configurations.all {\n    resolutionStrategy {\n        eachDependency { DependencyResolveDetails details ->", "configurations.all {\n    resolutionStrategy {\n        eachDependency { DependencyResolveDetails details ->" + rule)
    with open('app/build.gradle', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added kotlin-stdlib rule to app/build.gradle")
else:
    print("Already present")
