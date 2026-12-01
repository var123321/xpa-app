/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Fulguris/blob/main/LICENSE.CPAL-1.0.
 * The License is based on the Mozilla Public License Version 1.1, but Sections 14 and 15 have been
 * added to cover use of software over a computer network and provide for limited attribution for
 * the Original Developer. In addition, Exhibit A has been modified to be consistent with Exhibit B.
 *
 * Software distributed under the License is distributed on an "AS IS" basis, WITHOUT WARRANTY OF
 * ANY KIND, either express or implied. See the License for the specific language governing rights
 * and limitations under the License.
 *
 * The Original Code is Fulguris.
 *
 * The Original Developer is the Initial Developer.
 * The Initial Developer of the Original Code is Stéphane Lenclud.
 *
 * All portions of the code written by Stéphane Lenclud are Copyright © 2020 Stéphane Lenclud.
 * All Rights Reserved.
 */

package apex.browser.browser.sessions

import apex.browser.R
import apex.browser.activity.WebBrowserActivity
import apex.browser.animation.PremiumAnimations
import apex.browser.browser.SessionsManager
import apex.browser.browser.WebBrowser
import apex.browser.dialog.BrowserDialog
import apex.browser.extensions.launch
import apex.browser.extensions.toast
import apex.browser.utils.FileNameInputFilter
import apex.browser.utils.ItemDragDropSwipeViewHolder
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable


/**
 * The [RecyclerView.ViewHolder] for our session list.
 * That represents an item in our list, basically one session.
 */
class SessionViewHolder(
        view: View,
        private val iWebBrowser: WebBrowser,
        private val sessionsManager: SessionsManager
) : RecyclerView.ViewHolder(view), View.OnClickListener, View.OnLongClickListener,
    ItemDragDropSwipeViewHolder {


    // Using view binding won't give us much
    val textName: TextView = view.findViewById(R.id.text_name)
    val textTabCount: TextView = view.findViewById(R.id.text_tab_count)
    val buttonShare: ImageView = view.findViewById(R.id.button_share)
    val buttonEdit: ImageView = view.findViewById(R.id.button_edit)
    val buttonDelete: View = view.findViewById(R.id.button_delete)
    val iCardView: MaterialCardView = view.findViewById(R.id.layout_background)

    init {
        // Share this session as a "Focus Space" link. A space is a named set of tabs
        // encoded into an apex://space/v1/… link, so another Apex user can restore it
        // in one tap. See apex.browser.browser.sessions.FocusSpaces.
        buttonShare.setOnClickListener { shareSpace(it.context) }
        // Delete a session
        buttonDelete.setOnClickListener {
            // Just don't delete current session for now
            // TODO: implement a solution to indeed delete current session
            if (sessionsManager.currentSessionName() == session().name) {
                it.context.toast(R.string.session_cant_delete_current)
            } else {
                MaterialAlertDialogBuilder(it.context)
                        .setCancelable(true)
                        .setIcon(R.drawable.ic_delete_forever_outline)
                        .setTitle(R.string.dialog_title_session_deletion)
                        .setMessage(it.context.getString(R.string.dialog_message_session_deletion,session().name))
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_delete) { _, _ ->
                            // User confirmed deletion, go ahead then
                            sessionsManager.deleteSession(textName.tag as String)
                            // Refresh our list
                            (it.context as WebBrowserActivity).apply {
                                iMenuSessions.updateSessions()
                            }
                        }
                        .launch()
            }
        }

        // Edit session name
        buttonEdit.setOnClickListener{
            val dialogView = LayoutInflater.from(it.context).inflate(R.layout.dialog_edit_text, null)
            val textView = dialogView.findViewById<EditText>(R.id.dialog_edit_text)
            // Make sure user can only enter valid filename characters
            textView.filters = arrayOf<InputFilter>(FileNameInputFilter())

            // Init our text field with current name
            textView.setText(session().name)
            textView.selectAll()
            //textView.requestFocus()

            var dialog : Dialog? = null

            //textView.showSoftInputOnFocus
            /*
            textView.setOnFocusChangeListener{ view, hasFocus ->
                if (hasFocus) {
                    dialog?.window?.setSoftInputMode(SOFT_INPUT_STATE_VISIBLE);
                }
            }
             */

            dialog = BrowserDialog.showCustomDialog(it.context as Activity) {
                setTitle(R.string.session_name_prompt)
                setView(dialogView)
                setPositiveButton(R.string.action_ok) { _, _ ->
                    val newName = textView.text.toString()
                    // Check if session exists already to display proper error message
                    if (sessionsManager.isValidSessionName(newName)) {
                        // Proceed with session rename
                        sessionsManager.renameSession(textName.tag as String,newName)
                        // Make sure we update adapter list and thus edited item too
                        (iWebBrowser as WebBrowserActivity).iMenuSessions.updateSessions()
                    } else {
                        // We already have a session with that name, display an error message
                        context.toast(R.string.session_already_exists)
                    }
                }
            }

            /*
            dialog.setOnShowListener {
                val imm = dialog.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(textView, InputMethodManager.SHOW_IMPLICIT);
            }

             */

            //TODO: use on show listener?
            // TODO: we need to review our dialog APIs
            // See: https://stackoverflow.com/a/12997855/3969362
            // Trying to make it so that virtual keyboard opens up as the dialog opens
            //val imm = it.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            ////imm.showSoftInput(textView, InputMethodManager.SHOW_FORCED);
            //imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)

        }

        // Session item clicked
        iCardView.setOnClickListener{

            if (!iWebBrowser.getTabModel().isInitialized) {
                // We are still busy loading a session
                it.context.toast(R.string.busy)
                return@setOnClickListener
            }

            // User wants to switch session
            session().name.let { sessionName ->
                (it.context as WebBrowserActivity).apply {
                    tabsManager.switchToSession(sessionName)
                    if (!isEditModeEnabled()) {
                        iMenuSessions.dismiss()
                    } else {
                        // Update our list, notably current item
                        iWebBrowser.getTabModel().doOnceAfterInitialization {
                            iMenuSessions.updateSessions()
                            iMenuSessions.scrollToCurrentSession()
                        }
                    }
                }
            }
        }

        iCardView.setOnLongClickListener(this)
        PremiumAnimations.attachListItemFeedback(iCardView)
    }


    private fun session() = sessionsManager.session(textName.tag as String)


    //TODO: should we have dedicated click handlers instead of a switch?
    override fun onClick(v: View) {
        if (v === buttonDelete) {
            //uiController.tabCloseClicked(adapterPosition)
        } else if (v === iCardView) {
        }
    }

    override fun onLongClick(v: View): Boolean {
        // Deliberately unused: long-press on a session row is already taken by
        // ItemTouchHelper's drag-to-reorder (SessionsPopupWindow passes
        // `aLongPressDragEnabled = true`). Sharing is the row's share button instead.
        return false
    }

    /**
     * Encode this session as a Focus Space link and hand it to the system share sheet.
     *
     * The link carries only URLs and titles — never cookies, form data or WebView
     * state — so sharing a session cannot leak a logged-in page's contents.
     */
    private fun shareSpace(context: Context) {
        val activity = iWebBrowser as? WebBrowserActivity ?: return
        val sessionName = textName.tag as? String ?: return
        val space = activity.buildFocusSpace(sessionName)
        if (space == null || space.tabs.isEmpty()) {
            context.toast(R.string.focus_space_empty)
            return
        }
        val link = FocusSpaces.encode(space)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                context.getString(R.string.focus_space_share_subject, space.name)
            )
            putExtra(
                Intent.EXTRA_TEXT,
                context.getString(
                    R.string.focus_space_share_body,
                    space.name,
                    space.tabs.size,
                    link
                )
            )
        }
        context.startActivity(
            Intent.createChooser(send, context.getString(R.string.action_share_space))
        )
    }

    // From ItemTouchHelperViewHolder
    // Start dragging
    override fun onItemOperationStart() {
        iCardView.isDragged = true
    }

    // From ItemTouchHelperViewHolder
    // Stopped dragging
    override fun onItemOperationStop() {
        iCardView.isDragged = false
    }

    /**
     * Tell this view holder to start observing edit mode changes.
     */
    fun observeEditMode(observable: Observable<Boolean>): Disposable {
        return observable
                //.debounce(SEARCH_TYPING_INTERVAL, TimeUnit.MILLISECONDS)
                .distinctUntilChanged()
                // TODO: Is that needed? Is it not the default somehow?
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe { editMode ->

                    if (editMode) {
                        buttonEdit.visibility = View.VISIBLE
                        buttonDelete.visibility = View.VISIBLE
                        buttonShare.visibility = View.GONE
                    } else {
                        buttonEdit.visibility = View.GONE
                        buttonDelete.visibility = View.GONE
                        buttonShare.visibility = View.VISIBLE
                    }

                }
    }

    /**
     * Provide a string representation of our tab count. Return an empty string if tab count is not available.
     * Tab count may not be available for recovered sessions for instance.
     */
    fun tabCountLabel() = if (session().tabCount>0) session().tabCount.toString() else ""

    /**
     * Tell if edit mode is currently enabled
     */
    fun isEditModeEnabled() = buttonEdit.visibility == View.VISIBLE

}
