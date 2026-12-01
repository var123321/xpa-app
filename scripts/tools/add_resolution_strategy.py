with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

res_strategy = """
configurations.all {
    resolutionStrategy {
        eachDependency { DependencyResolveDetails details ->
            if (details.requested.group == 'androidx.core') {
                if (details.requested.name in ['core', 'core-ktx']) {
                    details.useVersion '1.15.0'
                }
            }
            if (details.requested.group == 'androidx.activity') {
                if (details.requested.name in ['activity', 'activity-ktx', 'activity-compose']) {
                    details.useVersion '1.9.3'
                }
            }
            if (details.requested.group == 'androidx.lifecycle') {
                details.useVersion '2.8.7'
            }
            if (details.requested.group.startsWith('org.jetbrains.compose')) {
                details.useVersion '1.7.1'
            }
            if (details.requested.group.startsWith('androidx.compose.') &&
                !details.requested.group.contains('material3') &&
                details.requested.name != 'compose-bom') {
                details.useVersion '1.7.5'
            }
        }
    }
}
"""

if "resolutionStrategy" not in text:
    text += "\n" + res_strategy
    with open('app/build.gradle', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added resolutionStrategy to app/build.gradle")
else:
    print("Already present")
