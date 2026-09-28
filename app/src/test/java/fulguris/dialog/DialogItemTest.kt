package apex.browser.dialog

import com.nhaarman.mockito_kotlin.mock
import com.nhaarman.mockito_kotlin.verify
import apex.browser.dialog.DialogItem
import org.junit.Test

/**
 * Unit tests for [DialogItem].
 */
class DialogItemTest {

    @Test
    fun `onClick triggers onClick function reference`() {
        // mock
        val onClick = mock<() -> Unit>()
        val dialogItem = DialogItem(title = 0, show = false, onClick = onClick)

        // train
        dialogItem.onClick()

        // verify
        verify(onClick).invoke()
    }
}
