"""Update BottomToolbar.kt with Apple Design springs, haptic tactile press states, and iOS menu sheet."""
import pathlib

file_path = pathlib.Path(r"app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt")
text = file_path.read_text(encoding="utf-8").replace("\r\n", "\n")

# 1. Add spring imports
old_imp = "import androidx.compose.animation.core.tween\n"
new_imp = (
    "import androidx.compose.animation.core.tween\n"
    "import androidx.compose.animation.core.spring\n"
    "import androidx.compose.animation.core.Spring\n"
    "import androidx.compose.ui.unit.Dp\n"
)
text = text.replace(old_imp, new_imp, 1)

# 2. Replace tween animations with Apple design spring physics
old_anim = """    val animWidth by animateDpAsState(targetWidth, animationSpec = tween(260, easing = FastOutSlowInEasing))
    val animHeight by animateDpAsState(targetHeight, animationSpec = tween(260, easing = FastOutSlowInEasing))
    val animRadius by animateDpAsState(targetRadius, animationSpec = tween(260, easing = FastOutSlowInEasing))"""

new_anim = """    val toolbarSpring = spring<Dp>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    val animWidth by animateDpAsState(targetWidth, animationSpec = toolbarSpring)
    val animHeight by animateDpAsState(targetHeight, animationSpec = toolbarSpring)
    val animRadius by animateDpAsState(targetRadius, animationSpec = toolbarSpring)"""

text = text.replace(old_anim, new_anim, 1)

# 3. Update SheetQuickAction to have press feedback (scale 0.94f) and haptics
old_quick = """@Composable
fun SheetQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {"""

new_quick = """@Composable
fun SheetQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {"""

text = text.replace(old_quick, new_quick, 1)

# 4. Update MenuRowItem to have tactile press state + right chevron
old_menu = """@Composable
fun MenuRowItem(
    title: String,
    emoji: String,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = emoji, fontSize = 18.sp)
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = colors.ds_text_primary,
            modifier = Modifier.weight(1f)
        )
    }
}"""

new_menu = """@Composable
fun MenuRowItem(
    title: String,
    emoji: String,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val rowBg = if (isPressed) colors.ds_fill_control else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(colors.ds_fill_control),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = colors.ds_text_primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "›",
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            color = colors.ds_text_secondary.copy(alpha = 0.5f)
        )
    }
}"""

text = text.replace(old_menu, new_menu, 1)

file_path.write_text(text, encoding="utf-8")
print("OK: BottomToolbar updated with Apple Design principles")
