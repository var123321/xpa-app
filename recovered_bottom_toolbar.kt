Created At: 2026-11-07T09:15:55+01:00
Completed At: 2026-11-07T09:15:56+01:00
Showing lines 1-100 of 1149
1: package apex.browser.ui.ios.toolbar
2: 
3: import android.view.HapticFeedbackConstants
4: import androidx.compose.animation.AnimatedVisibility
5: import androidx.compose.animation.core.animateDpAsState
6: import androidx.compose.animation.core.animateFloatAsState
7: import androidx.compose.animation.core.tween
8: import androidx.compose.animation.core.spring
9: import androidx.compose.animation.core.Spring
10: import androidx.compose.ui.unit.Dp
11: import androidx.compose.animation.fadeIn
12: import androidx.compose.animation.fadeOut
13: import androidx.compose.animation.scaleIn
14: import androidx.compose.animation.scaleOut
15: import androidx.compose.foundation.Canvas
16: import androidx.compose.foundation.background
17: import androidx.compose.foundation.border
18: import androidx.compose.foundation.clickable
19: import androidx.compose.foundation.gestures.awaitEachGesture
20: import androidx.compose.foundation.gestures.detectTapGestures
21: import androidx.compose.foundation.gestures.awaitFirstDown
22: import androidx.compose.ui.input.pointer.pointerInput
23: import androidx.compose.foundation.layout.fillMaxHeight
24: import androidx.compose.foundation.layout.fillMaxSize
25: import androidx.compose.foundation.interaction.MutableInteractionSource
26: import androidx.compose.foundation.interaction.collectIsPressedAsState
27: import androidx.compose.foundation.layout.Arrangement
28: import androidx.compose.foundation.layout.Box
29: import androidx.compose.foundation.layout.Column
30: import androidx.compose.foundation.layout.Row
31: import androidx.compose.foundation.layout.Spacer
32: import androidx.compose.foundation.layout.fillMaxWidth
33: import androidx.compose.foundation.layout.wrapContentSize
34: import androidx.compose.foundation.layout.wrapContentWidth
35: import androidx.compose.foundation.layout.height
36: import androidx.compose.foundation.layout.navigationBarsPadding
37: import androidx.compose.foundation.layout.offset
38: import androidx.compose.foundation.layout.padding
39: import androidx.compose.foundation.layout.size
40: import androidx.compose.foundation.layout.width
41: import androidx.compose.foundation.layout.widthIn
42: import androidx.compose.foundation.shape.CircleShape
43: import androidx.compose.foundation.shape.RoundedCornerShape
44: import androidx.compose.material.icons.Icons
45: import androidx.compose.material.icons.filled.Add
46: import androidx.compose.material.icons.filled.Close
47: import androidx.compose.material.icons.filled.Home
48: import androidx.compose.material.icons.filled.Lock
49: import androidx.compose.material.icons.filled.Refresh
50: import androidx.compose.material.icons.filled.Search
51: import androidx.compose.material.icons.filled.Settings
52: import androidx.compose.material.icons.filled.Share
53: import androidx.compose.material.icons.filled.Star
54: import androidx.compose.material.icons.automirrored.filled.ArrowBack
55: import androidx.compose.material.icons.automirrored.filled.ArrowForward
56: import androidx.compose.material3.Divider
57: import androidx.compose.material3.ExperimentalMaterial3Api
58: import androidx.compose.material3.Icon
59: import androidx.compose.material3.ModalBottomSheet
60: import androidx.compose.material3.Text
61: import androidx.compose.material3.rememberModalBottomSheetState
62: import androidx.compose.runtime.Composable
63: import androidx.compose.runtime.LaunchedEffect
64: import androidx.compose.runtime.getValue
65: import androidx.compose.runtime.mutableFloatStateOf
66: import androidx.compose.runtime.mutableIntStateOf
67: import androidx.compose.runtime.mutableStateOf
68: import androidx.compose.runtime.remember
69: import androidx.compose.runtime.rememberCoroutineScope
70: import androidx.compose.runtime.setValue
71: import androidx.compose.ui.Alignment
72: import androidx.compose.ui.Modifier
73: import androidx.compose.ui.draw.clip
74: import androidx.compose.ui.draw.scale
75: import androidx.compose.ui.draw.shadow
76: import androidx.compose.ui.geometry.Offset
77: import androidx.compose.ui.geometry.Size
78: import androidx.compose.ui.graphics.Color
79: import androidx.compose.ui.graphics.StrokeCap
80: import androidx.compose.ui.graphics.drawscope.Stroke
81: import androidx.compose.ui.graphics.vector.ImageVector
82: import androidx.compose.ui.platform.LocalConfiguration
83: import androidx.compose.ui.platform.LocalView
84: import androidx.compose.ui.text.font.FontWeight
85: import androidx.compose.ui.text.style.TextAlign
86: import androidx.compose.ui.text.style.TextOverflow
87: import androidx.compose.ui.unit.IntOffset
88: import androidx.compose.ui.unit.dp
89: import androidx.compose.ui.unit.sp
90: import apex.browser.ui.ios.tokens.ApexTokens
91: import apex.browser.ui.ios.tokens.LocalApexColors
92: import apex.browser.ui.ios.tokens.LocalApexDark
93: import com.slapps.cupertino.CupertinoButton
94: import com.slapps.cupertino.CupertinoButtonDefaults
95: import com.slapps.cupertino.CupertinoSwitch
96: import dev.chrisbanes.haze.HazeInput
97: import dev.chrisbanes.haze.HazeState
98: import dev.chrisbanes.haze.blur.hazeBlur
99: import androidx.compose.ui.draw.alpha
100: import androidx.compose.ui.res.painterResource