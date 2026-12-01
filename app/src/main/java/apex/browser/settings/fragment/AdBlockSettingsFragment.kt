package apex.browser.settings.fragment

import apex.browser.R
import apex.browser.adblock.AbpBlockerManager
import apex.browser.adblock.AbpListUpdater
import apex.browser.adblock.AbpUpdateMode
import apex.browser.extensions.launch
import apex.browser.extensions.toast
import apex.browser.extensions.withSingleChoiceItems
import apex.browser.settings.preferences.UserPreferences
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import jp.hazuki.yuzubrowser.adblock.repository.abp.AbpDao
import jp.hazuki.yuzubrowser.adblock.repository.abp.AbpEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.*
import javax.inject.Inject
import apex.browser.extensions.px

/**
 * Settings for the ad block mechanic.
 */
@AndroidEntryPoint
class AdBlockSettingsFragment : AbstractSettingsFragment() {

    @Inject internal lateinit var userPreferences: UserPreferences
    @Inject internal lateinit var abpListUpdater: AbpListUpdater
    @Inject internal lateinit var abpBlockerManager: AbpBlockerManager

    private lateinit var abpDao: AbpDao
    private val entityPrefs = mutableMapOf<Int, DetailSwitchPreference>()

    // App-lifetime scope instead of GlobalScope: blocklist updates and the post-destroy reload
    // must outlive this fragment, so use the structured SupervisorJob pattern from Component
    // (main/immediate is never used here; per-launch dispatchers are passed explicitly below).
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // if blocklist changed, they need to be reloaded, but this should happen only once
    //  if reloadLists is true, list reload will be launched onDestroy
    private var reloadLists = false

    // Tracks in-flight update jobs so onDestroy can wait for them to finish without polling.
    private val updateJobsMutex = Mutex()
    private val updateJobs = mutableListOf<Job>()

    // Deferred resolved by onActivityResult; replaces the fileUri polling loop.
    private var filePicker: CompletableDeferred<Uri?>? = null

    // Our preferences filters category, will contains our filters file entries
    private lateinit var filtersCategory: PreferenceGroup

    /**
     * See [AbstractSettingsFragment.titleResourceId]
     */
    override fun titleResourceId(): Int {
        return R.string.settings_adblock
    }

    override fun providePreferencesXmlResource(): Int = R.xml.preference_ad_block

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)

        //injector.inject(this)

        switchPreference(
            preference = getString(R.string.pref_key_content_control),
            isChecked = userPreferences.adBlockEnabled,
            onCheckChange = {
                userPreferences.adBlockEnabled = it
                // update enabled lists when enabling blocker
                if (it) {
                    updateFilterList(null, false)
                    reloadLists = true
                }
            }
        )

        filtersCategory = findPreference<PreferenceGroup>(getString(R.string.pref_key_content_control_filters))!!

        if (context != null) {

            abpDao = AbpDao(requireContext())

            clickableDynamicPreference(
                preference = getString(R.string.pref_key_blocklist_auto_update),
                summary = userPreferences.blockListAutoUpdate.toDisplayString(),
                onClick = { summaryUpdater ->
                        activity?.let { MaterialAlertDialogBuilder(it) }?.apply {
                            setTitle(R.string.blocklist_update)
                            val values = AbpUpdateMode.values().map { Pair(it, it.toDisplayString()) }
                            withSingleChoiceItems(values, userPreferences.blockListAutoUpdate) { _, item ->
                                userPreferences.blockListAutoUpdate = item
                                summaryUpdater.updateSummary(item.toDisplayString())
                            }
                            setPositiveButton(resources.getString(R.string.action_ok), null)
                        }?.launch()
                    true
                }
            )

            clickableDynamicPreference(
                preference = getString(R.string.pref_key_blocklist_auto_update_frequency),
                summary = userPreferences.blockListAutoUpdateFrequency.toUpdateFrequency(),
                onClick = { summaryUpdater ->
                    activity?.let { MaterialAlertDialogBuilder(it) }?.apply {
                        setCustomTitle(TextView(ContextThemeWrapper(context, R.style.MaterialAlertDialog_Material3)).apply {
                            setPadding(40, 30, 40, 10)
                            setText(R.string.blocklist_update_description)
                            textSize = 18f
                        })
                        val values = listOf(
                            Pair(1, resources.getString(R.string.block_remote_frequency_daily)),
                            Pair(7, resources.getString(R.string.block_remote_frequency_weekly)),
                            Pair(30, resources.getString(R.string.block_remote_frequency_monthly))
                        )
                        withSingleChoiceItems(values, userPreferences.blockListAutoUpdateFrequency) { _, item ->
                            userPreferences.blockListAutoUpdateFrequency = item
                            summaryUpdater.updateSummary(item.toUpdateFrequency())
                        }
                        setPositiveButton(R.string.action_ok, null)
                        setNeutralButton(R.string.blocklist_update_now) {_,_ ->
                            updateFilterList(null, true)
                        }
                    }?.launch()
                    true
                }
            )

            clickableDynamicPreference(
                preference = getString(R.string.pref_key_modify_filters),
                summary = userPreferences.modifyFilters.toModifySetting(),
                onClick = { summaryUpdater ->
                    activity?.let { MaterialAlertDialogBuilder(it) }?.apply {
                        setCustomTitle(TextView(ContextThemeWrapper(context, R.style.MaterialAlertDialog_Material3)).apply {
                            setPadding(22.px, 18.px, 22.px, 0.px)
                            setText(R.string.use_modify_filters_warning)
                            textSize = 15f
                        })
                        val values = listOf(
                            Pair(0, resources.getString(R.string.disable)),
                            Pair(1, resources.getString(R.string.modify_filters_not_for_main_frame)),
                            Pair(2, resources.getString(R.string.enable))
                        )
                        withSingleChoiceItems(values, userPreferences.modifyFilters) { _, item ->
                            userPreferences.modifyFilters = item
                            summaryUpdater.updateSummary(item.toModifySetting())
                        }
                        setPositiveButton(R.string.action_ok, null)
                    }?.launch()
                    true
                }
            )

            loadFilterLists()
        }
    }

    private fun loadFilterLists() {
        filtersCategory.removeAll()

        // "new list" button
        val newList = Preference(requireContext())
        newList.isSingleLineTitle = false
        newList.isIconSpaceReserved = false
        newList.title = resources.getString(R.string.add_blocklist)
        newList.icon = ResourcesCompat.getDrawable(resources,R.drawable.ic_add,requireActivity().theme)
        newList.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            val dialog = MaterialAlertDialogBuilder(requireContext())
                .setNeutralButton(R.string.action_cancel, null) // actually the negative button, but looks nicer this way
                .setNegativeButton(R.string.local_file) { _,_ -> showBlockList(AbpEntity(url = "file")) }
                .setPositiveButton(R.string.remote_file) { _,_ -> showBlockList(AbpEntity(url = "")) }
                .setTitle(R.string.add_blocklist)
                .setMessage(R.string.add_blocklist_hint)
                .create()
            dialog.show()
            true
        }
        filtersCategory.addPreference(newList)
        newList.dependency = getString(R.string.pref_key_content_control)

        // list of blocklists/entities
        for (entity in abpDao.getAll().sortedBy { it.title?.lowercase() }) {
            val entityPref = DetailSwitchPreference(
                requireContext(),
                onSwitchChanged = { enabled ->
                    entity.enabled = enabled
                    abpDao.update(entity)
                    if (enabled)
                        updateFilterList(entity, false) // check for update, entity may have been disabled for a longer time
                    reloadBlockLists()
                },
                onPreferenceClicked = {
                    showBlockList(entity)
                }
            ).apply {
                title = entity.title
                isChecked = entity.enabled
                isSingleLineTitle = false
            }
            entityPrefs[entity.entityId] = entityPref
            updateSummary(entity)
            filtersCategory.addPreference(entityPrefs[entity.entityId]!!)
            entityPref.dependency = getString(R.string.pref_key_content_control)
        }

    }

    private fun updateSummary(entity: AbpEntity) {
        if (entity.lastLocalUpdate > 0)
            entityPrefs[entity.entityId]?.summary = resources.getString(R.string.blocklist_last_update, DateFormat.getDateTimeInstance().format(Date(entity.lastLocalUpdate)))
        else
            entityPrefs[entity.entityId]?.summary = ""
    }

    // update filter list and adjust displayed last update time
    //  update all lists if no entity provided
    private fun updateFilterList(abpEntity: AbpEntity?, forceUpdate: Boolean) {
        val job = appScope.launch(Dispatchers.IO) {
            // do nothing if update not required
            if (!forceUpdate && abpEntity != null && !abpListUpdater.needsUpdate(abpEntity))
                return@launch

            activity?.runOnUiThread {
                if (abpEntity != null)
                    entityPrefs[abpEntity.entityId]?.summary = resources.getString(R.string.blocklist_updating)
            }
            val updated = if (abpEntity == null) abpListUpdater.updateAll(forceUpdate)
                else abpListUpdater.updateAbpEntity(abpEntity, forceUpdate)

            // delete temporary file
            //  this is necessary because all local blocklists use the same temporary file (uri)
            //  so it could happen that lists get mixed up via an old temporary blocklist file
            activity?.externalCacheDir?.let { File(it, BLOCK_LIST_FILE).delete() }

            if (updated)
                reloadBlockLists()

            // update the "last updated" times
            activity?.runOnUiThread {
                for (entity in abpDao.getAll())
                    updateSummary(entity)
            }
        }
        appScope.launch {
            updateJobsMutex.withLock { updateJobs.add(job) }
            job.join()
            updateJobsMutex.withLock { updateJobs.remove(job) }
        }
    }


    private fun showBlockList(entity: AbpEntity) {
        val builder = MaterialAlertDialogBuilder(requireContext())
        var dialog: AlertDialog? = null
        builder.setTitle(R.string.action_edit)
        val linearLayout = LinearLayout(context)
        linearLayout.orientation = LinearLayout.VERTICAL

        // edit field for blocklist title
        val title = EditText(context)
        title.inputType = InputType.TYPE_CLASS_TEXT
        title.setText(entity.title)
        title.hint = getString(R.string.hint_title)
        title.addTextChangedListener {
            entity.title = it.toString()
            updateButton(dialog?.getButton(AlertDialog.BUTTON_POSITIVE), entity.url, entity.title)
        }
        linearLayout.addView(title)

        var needsUpdate = false
        val oldUrl = entity.url

        // field for choosing file or url
        when {
            entity.url.startsWith("file") -> {
                val fileChooseButton = Button(context)
                fileChooseButton.text = if (entity.url == "file") getString(R.string.title_chooser)
                    else getString(R.string.local_file_replace)
                fileChooseButton.setOnClickListener {
                    // show file chooser
                    //  no storage permission necessary
                    val picker = CompletableDeferred<Uri?>()
                    filePicker = picker
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = TEXT_MIME_TYPE
                    }
                    startActivityForResult(intent, FILE_REQUEST_CODE)

                    // await the result without polling
                    lifecycleScope.launch {
                        val uri = picker.await()

                        // don't update if it's the fake http uri provided on file chooser cancel
                        if (uri?.scheme == "file") {
                            entity.url = uri.toString()
                            updateButton(dialog?.getButton(AlertDialog.BUTTON_POSITIVE), entity.url, entity.title)
                            fileChooseButton.text = getString(R.string.local_file_chosen)
                            needsUpdate = true
                        }
                    }
                }
                linearLayout.addView(fileChooseButton)
            }
            entity.url.toHttpUrlOrNull() != null || entity.url == "" -> {
                val url = EditText(context)
                url.inputType = InputType.TYPE_TEXT_VARIATION_URI
                url.setText(entity.url)
                url.hint = getString(R.string.hint_url)
                url.addTextChangedListener {
                    entity.url = it.toString()
                    updateButton(dialog?.getButton(AlertDialog.BUTTON_POSITIVE), entity.url, entity.title)
                }
                linearLayout.addView(url)
            }
        }

        // delete button
        // don't show for internal list or when creating a new entity
        if (entity.entityId != 0) {
            val delete = Button(context) // looks ugly, but works
            delete.text = resources.getString(R.string.blocklist_remove)
            // confirm deletion!
            delete.setOnClickListener {
                val confirmDialog = MaterialAlertDialogBuilder(requireContext())
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        abpDao.delete(entity)
                        dialog?.dismiss()
                        filtersCategory.removePreference(entityPrefs[entity.entityId]!!)
                        reloadBlockLists()
                    }
                    .setTitle(resources.getString(R.string.blocklist_remove_confirm, entity.title))
                    .create()
                confirmDialog.show()
            }
            linearLayout.addView(delete)
        }

        // update button
        if (entity.entityId != 0 && entity.url.toHttpUrlOrNull() != null) {
            val updateListButton = Button(context)
            updateListButton.text = resources.getString(R.string.blocklist_update)
            updateListButton.setOnClickListener {
                updateFilterList(entity, true)
            }
            linearLayout.addView(updateListButton)
        }

        // arbitrary numbers that look ok on my phone -> ok for other phones?
        linearLayout.setPadding(30,10,30,10)

        builder.setView(linearLayout)
        builder.setNegativeButton(R.string.action_cancel, null)
        builder.setPositiveButton(R.string.action_ok) { _,_ ->

            entity.title = title.text.toString()

            // make sure list is reloaded if url changed
            if (oldUrl != entity.url) {
                entity.lastLocalUpdate = 0
                entity.lastModified = null
                needsUpdate = true
            }

            if (entity.entityId == 0) // id == 0 if new entity was added, we want to update it immediately
                needsUpdate = true
            val newId = abpDao.update(entity)

            // check for update (after abpDao.update!)
            if (needsUpdate)
                updateFilterList(entity, needsUpdate)

            if (entityPrefs[newId] == null) // not in entityPrefs if new
                loadFilterLists() // load lists again, to get alphabetical order
            else
                entityPrefs[entity.entityId]?.title = entity.title
        }
        dialog = builder.create()
        dialog.show()
        updateButton(dialog.getButton(AlertDialog.BUTTON_POSITIVE), entity.url, entity.title)
    }

    // list should be reloaded only once
    //  this is done when leaving settings screen
    //  joint lists are removed immediately to avoid using them if app is stopped without leaving the setting screen
    private fun reloadBlockLists() {
        reloadLists = true
        abpBlockerManager.removeJointLists()
    }

    // disable ok button if url or title not valid
    private fun updateButton(button: Button?, url: String, title: String?) {
        if (title?.contains("§§") == true || title.isNullOrBlank()) {
            button?.text = resources.getText(R.string.invalid_title)
            button?.isEnabled = false
            return
        }
        // TODO: if user enters 'file:' for a http url, ok button will be shown (of course update will fail)
        if ((url.toHttpUrlOrNull() == null || url.contains("§§")) && !url.startsWith("file:")) {
            button?.text = if (url.startsWith("file")) "no file chosen" else resources.getText(R.string.invalid_url)
            button?.isEnabled = false
            return
        }
        button?.text = resources.getString(R.string.action_ok)
        button?.isEnabled = true
    }

    private fun AbpUpdateMode.toDisplayString(): String = getString(when (this) {
        AbpUpdateMode.NONE -> R.string.blocklist_update_off
        AbpUpdateMode.WIFI_ONLY -> R.string.blocklist_update_wifi
        AbpUpdateMode.ALWAYS -> R.string.blocklist_update_on
    })

    private fun Int.toUpdateFrequency() = when(this) {
        1 -> resources.getString(R.string.block_remote_frequency_daily)
        7 -> resources.getString(R.string.block_remote_frequency_weekly)
        30 -> resources.getString(R.string.block_remote_frequency_monthly)
        else -> "" //should not happen
    }

    private fun Int.toModifySetting() = when(this) {
        0 -> resources.getString(R.string.disable)
        1 -> resources.getString(R.string.modify_filters_not_for_main_frame)
        2 -> resources.getString(R.string.enable)
        else -> "" //should not happen
    }

    override fun onDestroy() {
        super.onDestroy()
        // Wait for all in-flight updates to finish before reloading lists.
        // Uses job.join() instead of polling so no CPU is wasted.
        if (reloadLists || updateJobs.isNotEmpty()) {
            appScope.launch(Dispatchers.Default) {
                val snapshot = updateJobsMutex.withLock { updateJobs.toList() }
                snapshot.forEach { it.join() }
                if (reloadLists)
                    abpBlockerManager.loadLists()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == FILE_REQUEST_CODE) {
            if (resultCode == Activity.RESULT_OK) {
                val dataUri = data?.data ?: run { filePicker?.complete(null); return }
                val cacheDir = activity?.externalCacheDir ?: run { filePicker?.complete(null); return }
                val inputStream = activity?.contentResolver?.openInputStream(dataUri) ?: run { filePicker?.complete(null); return }
                try {
                    // copy file to temporary file, like done by lightning
                    val outputFile = File(cacheDir, BLOCK_LIST_FILE)
                    inputStream.copyTo(outputFile.outputStream())
                    filePicker?.complete(Uri.fromFile(outputFile))
                    return
                } catch (exception: IOException) {
                    filePicker?.complete(null)
                    return
                }
            } else {
                activity?.toast(R.string.action_message_canceled)
                // signal cancellation to the awaiting coroutine
                filePicker?.complete(null)
            }
        }
        super.onActivityResult(requestCode, resultCode, data)
    }


    companion object {
        private const val FILE_REQUEST_CODE = 100
        private const val BLOCK_LIST_FILE = "local_blocklist.txt"
        private const val TEXT_MIME_TYPE = "text/*"
    }
}
