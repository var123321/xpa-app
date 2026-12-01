bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    bt = f.read()

c_start = bt.find('} else if (isCompact && !isHomePage) {')
c_end = bt.find('} else {\n                // Expanded Safari Toolbar')

new_compact = """} else if (isCompact && !isHomePage) {
                // Sleek floating compact pill: Left lock/assistant badge + Assistant, Right domain
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onExpandToolbar()
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: tinted circular badge + Assistant
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.ds_tint.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = colors.ds_tint,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Assistant",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ds_text_primary
                        )
                    }

                    // Right: Domain name (e.g. github.com, netflix.com)
                    Text(
                        text = displayDomain.ifEmpty { "apex" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = colors.ds_text_secondary,
                        maxLines = 1
                    )
                }
            """

assert c_start != -1 and c_end != -1
bt = bt[:c_start] + new_compact + bt[c_end:]

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(bt)

print('Updated compact row in BottomToolbar.kt')
