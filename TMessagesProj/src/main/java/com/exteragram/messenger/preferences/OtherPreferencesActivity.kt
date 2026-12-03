/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences

import android.content.Context
import android.content.DialogInterface
import android.os.CountDownTimer
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import com.exteragram.messenger.*
import com.exteragram.messenger.backup.PreferencesUtils
import com.exteragram.messenger.components.supporter.SupportBannerCell
import com.exteragram.messenger.export.ui.ExportActivity
import com.exteragram.messenger.utils.system.VibratorUtils
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.messenger.Utilities
import org.telegram.messenger.browser.Browser
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_account
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.IconBackgroundColors
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList
import java.util.Locale

class OtherPreferencesActivity : BasePreferencesActivity() {

    companion object {
        private const val URL_BUY_ME_A_COFFEE = "https://buymeacoffee.com/jayantic101"
        private const val URL_GITHUB = "https://github.com/JAY01-CYBER/ExteraFork"
        private const val URL_CHANNEL = "https://t.me/ExteraFork"

        fun getDonates(): List<Donate> = emptyList()
    }

    enum class OtherItem {
        CRASHLYTICS,
        ANALYTICS,
        EXPORT_SETTINGS,
        EXPORT_DATA,
        RESET_SETTINGS,
        DELETE_ACCOUNT,
        SUPPORT_BANNER,
        DONATE;

        val id: Int = ordinal + 1
    }

    data class Donate(
        val name: String,
        val details: String,
        val subtitle: String? = null,
        val iconResId: Int = R.drawable.extera_heart_large,
        val iconColor: Int = 0xFFFF813F.toInt()
    )

    private val donates = listOf(
        Donate(
            name = "Buy Me a Coffee",
            details = URL_BUY_ME_A_COFFEE,
            subtitle = "jayantic101",
            iconResId = R.drawable.extera_heart_large,
            iconColor = 0xFFFF813F.toInt()
        ),
        Donate(
            name = "GitHub Repository",
            details = URL_GITHUB,
            subtitle = "JAY01-CYBER",
            iconResId = R.drawable.pillstack_github,
            iconColor = IconBackgroundColors.GRAY.top
        ),
        Donate(
            name = "Official Channel",
            details = URL_CHANNEL,
            subtitle = "@ExteraFork",
            iconResId = R.drawable.ic_exterafork_badge,
            iconColor = 0xFF2AABEE.toInt()
        )
    )

    private lateinit var supportBanner: SupportBannerCell

    override fun onResume() {
        super.onResume()
        if (::supportBanner.isInitialized) {
            supportBanner.update(false)
        }
    }

    override fun createView(context: Context): View {
        supportBanner = SupportBannerCell(
            context,
            currentAccount,
            resourceProvider,
            { openSupportUrl(URL_BUY_ME_A_COFFEE) },
            { openSupportUrl(URL_BUY_ME_A_COFFEE) }
        )
        return super.createView(context)
    }

    override fun getTitle(): String = getString(R.string.LocalOther)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(supportBanner).setId(OtherItem.SUPPORT_BANNER.id))

        donates.forEachIndexed { i, donate ->
            val item = uButton(OtherItem.DONATE.id + i, donate.name, value = donate.subtitle, searchable = true).apply {
                setColorfulIcon(donate.iconResId, donate.iconColor)
            }
            items.add(item)
        }
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Google"))
        items.add(uCheck(OtherItem.CRASHLYTICS, "Crashlytics", useGoogleCrashlytics, icon = R.drawable.msg_report, linkAlias = "crashlytics"))
        items.add(uCheck(OtherItem.ANALYTICS, "Analytics", useGoogleAnalytics, icon = R.drawable.msg_data, linkAlias = "analytics"))
        items.add(UItem.asShadow(getString(R.string.AnalyticsInfo)))

        items.add(uButton(OtherItem.EXPORT_DATA, getString(R.string.ExportData), R.drawable.msg_archive, linkAlias = "exportData"))
        items.add(uButton(OtherItem.EXPORT_SETTINGS, getString(R.string.ExportSettings), R.drawable.msg_settings, linkAlias = "exportSettings"))
        items.add(uButton(OtherItem.RESET_SETTINGS, getString(R.string.ResetSettings), R.drawable.msg_reset, linkAlias = "resetSettings"))
        items.add(uButton(OtherItem.DELETE_ACCOUNT, getString(R.string.DeleteAccount), R.drawable.msg_clearcache, red = true, linkAlias = "deleteAccount"))
        items.add(UItem.asShadow())
    }

    override fun onLongClick(item: UItem, view: View, position: Int, x: Float, y: Float): Boolean {
        val id = item.id
        if (id >= OtherItem.DONATE.id && id < OtherItem.DONATE.id + donates.size) {
            val donate = donates[id - OtherItem.DONATE.id]
            if (AndroidUtilities.addToClipboard(donate.details)) {
                BulletinFactory.of(this).createCopyBulletin(getString(R.string.TextCopied)).show()
            }
            view.performHapticFeedback(
                VibratorUtils.getType(HapticFeedbackConstants.KEYBOARD_TAP),
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            return true
        }
        return super.onLongClick(item, view, position, x, y)
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val id = item.id
        if (id >= OtherItem.DONATE.id && id < OtherItem.DONATE.id + donates.size) {
            openSupportUrl(donates[id - OtherItem.DONATE.id].details)
            return
        }

        if (id <= 0 || id >= OtherItem.DONATE.id) return
        val clickedItem = OtherItem.entries[id - 1]
        when (clickedItem) {
            OtherItem.CRASHLYTICS -> {
                toggleBooleanSettingAndRefresh(item) { useGoogleCrashlytics = it }
                handleCrashlyticsClick()
            }
            OtherItem.ANALYTICS -> {
                toggleBooleanSettingAndRefresh(item) { useGoogleAnalytics = it }
                handleAnalyticsClick()
            }
            OtherItem.RESET_SETTINGS -> handleResetSettingsClick()
            OtherItem.DELETE_ACCOUNT -> handleDeleteAccountClick()
            OtherItem.EXPORT_SETTINGS -> PreferencesUtils.getInstance().exportSettings(this)
            OtherItem.EXPORT_DATA -> ExportActivity.open(this)
            else -> {}
        }
    }

    private fun openSupportUrl(url: String) {
        val activity = parentActivity ?: return
        Browser.openUrl(activity, url)
    }

    private fun handleCrashlyticsClick() =
        ApplicationLoader.getFirebaseCrashlytics()?.isCrashlyticsCollectionEnabled = useGoogleCrashlytics

    private fun handleAnalyticsClick() = ApplicationLoader.getFirebaseAnalytics()?.let {
        it.setAnalyticsCollectionEnabled(useGoogleAnalytics)
        if (!useGoogleAnalytics) it.resetAnalyticsData()
    }

    private fun handleResetSettingsClick() {
        val dialog = AlertDialog.Builder(parentActivity).apply {
            setMessage(AndroidUtilities.replaceTags(getString(R.string.ResetPreferencesInfo)))
            setTitle(getString(R.string.ResetSettings))
            setNegativeButton(getString(R.string.Cancel), null)
            setPositiveButton(getString(R.string.Reset)) { _, _ ->
                PreferencesUtils.clearPreferences()
                parentLayout.rebuildFragments(0)
                notificationCenter.postNotificationName(NotificationCenter.mainUserInfoChanged)
                notificationCenter.postNotificationName(NotificationCenter.dialogFiltersUpdated)
                LocaleController.getInstance().recreateFormatters()
                Theme.reloadAllResources(parentActivity)
                BulletinFactory.of(this@OtherPreferencesActivity)
                    .createErrorBulletin(getString(R.string.ResetPreferences), resourceProvider).show()
            }
        }.create()
        showDialog(dialog)
        (dialog.getButton(DialogInterface.BUTTON_POSITIVE) as? TextView)
            ?.setTextColor(Theme.getColor(Theme.key_text_RedBold))
    }

    private fun handleDeleteAccountClick() {
        val builder = AlertDialog.Builder(parentActivity).apply {
            setMessage(getString(R.string.TosDeclineDeleteAccount))
            setTitle(getString(R.string.DeleteAccount))
            setPositiveButton(getString(R.string.Deactivate)) { _, _ ->
                val progressDialog = AlertDialog(parentActivity, AlertDialog.ALERT_TYPE_SPINNER).apply {
                    setCanCancel(false)
                    show()
                }

                Utilities.globalQueue.postRunnable({
                    connectionsManager.sendRequest(TL_account.deleteAccount().apply {
                        reason = "ExteraFork"
                    }) { response, error -> AndroidUtilities.runOnUIThread {
                        try {
                            progressDialog.dismiss()
                        } catch (e: Exception) {
                            FileLog.e(e)
                        }

                        if (response is TLRPC.TL_boolTrue) {
                            messagesController.performLogout(0)
                            return@runOnUIThread
                        }

                        if (error == null || error.code != -1000) {
                            val extra = error?.text?.let { " (" + it + ")" }.orEmpty()
                            val errorText = getString(R.string.ErrorOccurred) + extra
                            AlertDialog.Builder(parentActivity).apply {
                                setTitle(getString(R.string.AppName))
                                setMessage(errorText)
                                setPositiveButton(getString(R.string.OK), null)
                                show()
                            }
                        }
                    }}
                }, 500)
            }
            setNegativeButton(getString(R.string.Cancel), null)
        }

        builder.create().apply {
            setOnShowListener {
                val button = this.getButton(AlertDialog.BUTTON_POSITIVE) as? TextView ?: return@setOnShowListener
                button.setTextColor(Theme.getColor(Theme.key_text_RedBold))
                button.isEnabled = false
                val buttonText = button.text

                object : CountDownTimer(30000, 100) {
                    override fun onTick(millisUntilFinished: Long) {
                        button.text = String.format(Locale.getDefault(), "%s • %d", buttonText, millisUntilFinished / 1000 + 1)
                    }

                    override fun onFinish() {
                        button.text = buttonText
                        button.isEnabled = true
                    }
                }.start()
            }
        }.also { showDialog(it) }
    }
}
