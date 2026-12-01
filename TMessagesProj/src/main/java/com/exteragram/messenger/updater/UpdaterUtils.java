/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.updater;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;

import com.exteragram.messenger.icons.IconManager;
import com.exteragram.messenger.utils.AppUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.XiaomiUtilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.StickerImageView;
import org.telegram.ui.LaunchActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class UpdaterUtils {

    private static final String GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/JAY01-CYBER/ExteraFork/releases/latest";

    @SuppressLint("StaticFieldLeak")
    private static AlertDialog dialog;

    private static volatile String githubApkUrl;
    private static volatile String githubApkFileName;
    private static volatile boolean githubDownloading;
    private static volatile boolean githubCancelRequested;
    private static volatile float githubDownloadProgress;

    public static boolean isGithubUpdate() {
        return !TextUtils.isEmpty(githubApkUrl) && !TextUtils.isEmpty(githubApkFileName);
    }

    public static boolean isGithubDownloading() {
        return githubDownloading;
    }

    public static float getGithubProgress() {
        return githubDownloadProgress;
    }

    public static File getGithubApkFile() {
        if (TextUtils.isEmpty(githubApkFileName)) {
            return null;
        }
        return new File(AndroidUtilities.getCacheDir(), githubApkFileName);
    }

    public static void cancelGithubDownload() {
        githubCancelRequested = true;
    }

    public static void getAppUpdate(Utilities.Callback2<TLRPC.TL_help_appUpdate, TLRPC.TL_error> callback) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                HttpURLConnection conn = openConnectionWithRedirects(GITHUB_LATEST_RELEASE_API);
                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    runCallbackError(callback, "GITHUB_HTTP_" + code);
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                }

                JSONObject release = new JSONObject(sb.toString());
                if (release.optBoolean("draft", false)) {
                    runCallbackError(callback, "NO_UPDATE_METADATA");
                    return;
                }

                String tagName = release.optString("tag_name", "").trim();
                String remoteVersion = cleanVersion(tagName);
                String currentVersion = cleanVersion(getCurrentVersionName());

                if (TextUtils.isEmpty(remoteVersion) || !isNewerVersion(remoteVersion, currentVersion)) {
                    runCallbackError(callback, "NO_UPDATE_METADATA");
                    return;
                }

                JSONArray assets = release.optJSONArray("assets");
                if (assets == null || assets.length() == 0) {
                    runCallbackError(callback, "NO_APK_ASSET");
                    return;
                }

                JSONObject selectedAsset = selectBestApkAsset(assets);
                if (selectedAsset == null) {
                    runCallbackError(callback, "NO_APK_ASSET");
                    return;
                }

                String expectedFlavor = BuildVars.IS_LITE_VERSION ? "lite" : "full";
                String assetName = selectedAsset.optString("name", "ExteraFork-" + expectedFlavor + "-arm64-v8a.apk");
                String downloadUrl = selectedAsset.optString("browser_download_url", "");
                long assetSize = selectedAsset.optLong("size", 0L);

                if (TextUtils.isEmpty(downloadUrl)) {
                    runCallbackError(callback, "NO_DOWNLOAD_URL");
                    return;
                }

                githubApkUrl = downloadUrl;
                githubApkFileName = assetName;

                TLRPC.TL_help_appUpdate update = new TLRPC.TL_help_appUpdate();
                update.id = Math.abs(tagName.hashCode()) + 1;
                update.version = remoteVersion;
                update.can_not_skip = false;

                String body = release.optString("body", "").trim();
                String releaseTitle = release.optString("name", "").trim();
                if (!TextUtils.isEmpty(releaseTitle) && !TextUtils.isEmpty(body)) {
                    update.text = releaseTitle + "\n\n" + body;
                } else if (!TextUtils.isEmpty(body)) {
                    update.text = body;
                } else {
                    update.text = releaseTitle;
                }

                TLRPC.TL_document doc = new TLRPC.TL_document();
                doc.id = update.id;
                doc.size = assetSize;
                doc.mime_type = "application/vnd.android.package-archive";
                TLRPC.TL_documentAttributeFilename fileAttr = new TLRPC.TL_documentAttributeFilename();
                fileAttr.file_name = assetName;
                doc.attributes.add(fileAttr);

                update.document = doc;
                update.flags |= 2;

                AndroidUtilities.runOnUIThread(() -> callback.run(update, null));
            } catch (Exception e) {
                FileLog.e(e);
                runCallbackError(callback, "NO_UPDATE_METADATA");
            }
        });
    }

    private static void runCallbackError(Utilities.Callback2<TLRPC.TL_help_appUpdate, TLRPC.TL_error> callback, String text) {
        TLRPC.TL_error error = new TLRPC.TL_error();
        error.text = text;
        AndroidUtilities.runOnUIThread(() -> callback.run(new TLRPC.TL_help_appUpdate(), error));
    }

    private static JSONObject selectBestApkAsset(JSONArray assets) {
        String expectedFlavor = BuildVars.IS_LITE_VERSION ? "lite" : "full";
        String primaryAbi = (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0) ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";

        JSONObject flavorMatch = null;
        JSONObject anyApk = null;

        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) continue;
            String name = asset.optString("name", "");
            String lower = name.toLowerCase();
            if (!lower.endsWith(".apk")) continue;
            if (anyApk == null) {
                anyApk = asset;
            }
            if (lower.contains(expectedFlavor)) {
                if (flavorMatch == null) {
                    flavorMatch = asset;
                }
                if (!TextUtils.isEmpty(primaryAbi) && lower.contains(primaryAbi.toLowerCase())) {
                    return asset;
                }
            }
        }
        return flavorMatch != null ? flavorMatch : anyApk;
    }

    private static String getCurrentVersionName() {
        try {
            PackageInfo pInfo = ApplicationLoader.applicationContext.getPackageManager()
                    .getPackageInfo(ApplicationLoader.getApplicationId(), 0);
            return pInfo.versionName != null ? pInfo.versionName : "0.0.1";
        } catch (Exception e) {
            return "0.0.1";
        }
    }

    private static String cleanVersion(String v) {
        if (v == null) return "";
        v = v.trim();
        if (v.startsWith("v") || v.startsWith("V")) {
            v = v.substring(1);
        }
        int dash = v.indexOf('-');
        if (dash > 0) {
            v = v.substring(0, dash);
        }
        return v.trim();
    }

    private static boolean isNewerVersion(String remote, String current) {
        String[] rParts = remote.split("\\.");
        String[] cParts = current.split("\\.");
        int len = Math.max(rParts.length, cParts.length);
        for (int i = 0; i < len; i++) {
            int rNum = i < rParts.length ? parseIntSafe(rParts[i]) : 0;
            int cNum = i < cParts.length ? parseIntSafe(cParts[i]) : 0;
            if (rNum > cNum) return true;
            if (rNum < cNum) return false;
        }
        return false;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    private static HttpURLConnection openConnectionWithRedirects(String urlStr) throws IOException {
        String currentUrl = urlStr;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "ExteraFork-Android");
            if (currentUrl.contains("api.github.com")) {
                conn.setRequestProperty("Accept", "application/vnd.github+json");
            }
            int status = conn.getResponseCode();
            if (status == HttpURLConnection.HTTP_MOVED_TEMP
                    || status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_SEE_OTHER
                    || status == 307
                    || status == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (TextUtils.isEmpty(location)) {
                    throw new IOException("Redirect without Location header");
                }
                currentUrl = location;
                continue;
            }
            return conn;
        }
        throw new IOException("Too many redirects");
    }

    public static void downloadGithubUpdate(int account) {
        if (!isGithubUpdate() || githubDownloading) {
            return;
        }
        File targetFile = getGithubApkFile();
        if (targetFile == null) {
            return;
        }
        if (targetFile.exists()) {
            if (LaunchActivity.instance != null) {
                installGithubUpdate(LaunchActivity.instance);
            }
            return;
        }

        githubDownloading = true;
        githubCancelRequested = false;
        githubDownloadProgress = 0f;

        String attachName = SharedConfig.pendingAppUpdate != null && SharedConfig.pendingAppUpdate.document != null
                ? FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document)
                : githubApkFileName;

        AndroidUtilities.runOnUIThread(() ->
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.fileLoadProgressChanged, attachName, 0L, 100L)
        );

        Utilities.globalQueue.postRunnable(() -> {
            File tempFile = new File(targetFile.getParentFile(), targetFile.getName() + ".tmp");
            try {
                HttpURLConnection conn = openConnectionWithRedirects(githubApkUrl);
                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new IOException("HTTP " + code);
                }
                long totalBytes = conn.getContentLengthLong();
                if (totalBytes <= 0 && SharedConfig.pendingAppUpdate != null && SharedConfig.pendingAppUpdate.document != null) {
                    totalBytes = SharedConfig.pendingAppUpdate.document.size;
                }
                final long totalFinal = Math.max(totalBytes, 1L);

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tempFile)) {
                    byte[] buffer = new byte[16384];
                    long downloaded = 0;
                    long lastNotifyTime = 0;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (githubCancelRequested) {
                            throw new IOException("Download cancelled");
                        }
                        out.write(buffer, 0, read);
                        downloaded += read;
                        githubDownloadProgress = Math.min(1f, downloaded / (float) totalFinal);

                        long now = System.currentTimeMillis();
                        if (now - lastNotifyTime >= 150) {
                            lastNotifyTime = now;
                            final long loadedFinal = downloaded;
                            AndroidUtilities.runOnUIThread(() ->
                                    NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.fileLoadProgressChanged, attachName, loadedFinal, totalFinal)
                            );
                        }
                    }
                    out.flush();
                }

                if (targetFile.exists()) {
                    targetFile.delete();
                }
                if (!tempFile.renameTo(targetFile)) {
                    throw new IOException("Failed to finalize downloaded APK");
                }

                githubDownloading = false;
                githubDownloadProgress = 1f;
                AndroidUtilities.runOnUIThread(() -> {
                    NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.fileLoaded, attachName, targetFile.getAbsolutePath());
                    if (LaunchActivity.instance != null) {
                        installGithubUpdate(LaunchActivity.instance);
                    }
                });
            } catch (Exception e) {
                FileLog.e(e);
                if (tempFile.exists()) {
                    tempFile.delete();
                }
                githubDownloading = false;
                githubDownloadProgress = 0f;
                AndroidUtilities.runOnUIThread(() ->
                        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.fileLoadFailed, attachName, 0)
                );
            }
        });
    }

    public static void installGithubUpdate(Activity context) {
        if (context == null) {
            return;
        }
        File apk = getGithubApkFile();
        if (apk == null || !apk.exists()) {
            return;
        }
        if (XiaomiUtilities.isMIUI()) {
            AndroidUtilities.openForView(apk, "install.apk", "application/vnd.android.package-archive", context, null, false);
            return;
        }
        if (dialog != null && dialog.isShowing()) {
            return;
        }
        showInstallDialog(context);
        Utilities.globalQueue.postRunnable(() -> {
            var receiver = register(context, () -> {
                if (dialog != null) {
                    dialog.dismiss();
                    dialog = null;
                }
            });
            installApk(context, apk);
            Intent intent = receiver.waitIntent();
            if (intent != null) {
                context.startActivity(intent);
            }
        });
    }

    public static void installUpdate(Activity context, TLRPC.Document document) {
        if (isGithubUpdate()) {
            installGithubUpdate(context);
            return;
        }
        if (context == null || document == null) {
            return;
        }
        if (XiaomiUtilities.isMIUI()) {
            AndroidUtilities.openForView(document, context);
            return;
        }
        var apk = FileLoader.getInstance(UserConfig.selectedAccount).getPathToAttach(document, true);
        if (apk == null) {
            return;
        }
        if (dialog != null && dialog.isShowing()) {
            return;
        }
        showInstallDialog(context);
        Utilities.globalQueue.postRunnable(() -> {
            var receiver = register(context, () -> {
                if (dialog != null) {
                    dialog.dismiss();
                    dialog = null;
                }
            });
            installApk(context, apk);
            Intent intent = receiver.waitIntent();
            if (intent != null) {
                context.startActivity(intent);
            }
        });
    }

    private static void showInstallDialog(Activity context) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 4, 4, 4, 4));

        StickerImageView imageView = new StickerImageView(context, UserConfig.selectedAccount);
        imageView.setStickerPackName("UtyaDuckFull");
        imageView.setStickerNum(0);
        imageView.getImageReceiver().setAutoRepeat(1);
        linearLayout.addView(imageView, LayoutHelper.createLinear(160, 160, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 24, 17, 0));

        TextView textView = new TextView(context);
        textView.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setText(LocaleController.getString(R.string.UpdateInstalling));
        linearLayout.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 20, 17, 0));

        TextView textView2 = new TextView(context);
        textView2.setGravity(Gravity.CENTER);
        textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        textView2.setTextColor(Theme.getColor(Theme.key_dialogTextGray));
        textView2.setText(Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context) ?
                LocaleController.getString(R.string.UpdateInstallingRelaunch) :
                LocaleController.getString(R.string.UpdateInstallingNotification));
        linearLayout.addView(textView2, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 4, 17, 24));

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setView(linearLayout);
        dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(false);
        dialog.show();
    }

    private static void installApk(Activity context, File apk) {
        var flag = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
        var action = UpdaterUtils.class.getName();
        var intent = new Intent(action).setPackage(context.getPackageName());
        var pending = PendingIntent.getBroadcast(context, 0, intent, flag);

        var installer = context.getPackageManager().getPackageInstaller();
        var params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        try (PackageInstaller.Session session = installer.openSession(installer.createSession(params))) {
            try (OutputStream out = session.openWrite(apk.getName(), 0, apk.length());
                 FileInputStream in = new FileInputStream(apk)) {
                transfer(in, out);
            }
            session.commit(pending.getIntentSender());
        } catch (IOException e) {
            FileLog.e(e);
            handleInstallError(context, apk, e);
        }
    }

    private static void handleInstallError(Activity context, File apk, IOException e) {
        AndroidUtilities.runOnUIThread(() -> {
            if (dialog != null) {
                dialog.dismiss();
                dialog = null;
            }
        });
        AlertsCreator.createSimpleAlert(context, LocaleController.getString(R.string.ErrorOccurred) + "\n" + e.getLocalizedMessage()).show();
        AndroidUtilities.openForView(apk, "install.apk", "application/vnd.android.package-archive", context, null, false);
    }

    private static void transfer(InputStream in, OutputStream out) throws IOException {
        int size = 8192;
        var buffer = new byte[size];
        int read;
        while ((read = in.read(buffer, 0, size)) >= 0) {
            out.write(buffer, 0, read);
        }
    }

    private static InstallReceiver register(Context context, Runnable onSuccess) {
        var receiver = new InstallReceiver(context, ApplicationLoader.getApplicationId(), onSuccess);
        ContextCompat.registerReceiver(context, receiver, new IntentFilter(UpdaterUtils.class.getName()), ContextCompat.RECEIVER_NOT_EXPORTED);
        return receiver;
    }

    private static class InstallReceiver extends BroadcastReceiver {
        private final Context context;
        private final String packageName;
        private final Runnable onSuccess;
        private final CountDownLatch latch = new CountDownLatch(1);
        private Intent intent = null;

        private InstallReceiver(Context context, String packageName, Runnable onSuccess) {
            this.context = context;
            this.packageName = packageName;
            this.onSuccess = onSuccess;
        }

        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_PACKAGE_ADDED.equals(i.getAction())) {
                Uri data = i.getData();
                if (data == null || onSuccess == null) return;
                String pkg = data.getSchemeSpecificPart();
                if (pkg.equals(packageName)) {
                    onSuccess.run();
                    context.unregisterReceiver(this);
                }
                return;
            }
            handlePackageInstallerResult(i);
        }

        @SuppressWarnings("fallthrough")
        private void handlePackageInstallerResult(Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE_INVALID);
            switch (status) {
                case PackageInstaller.STATUS_PENDING_USER_ACTION:
                    intent = IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent.class);
                    break;
                case PackageInstaller.STATUS_FAILURE:
                case PackageInstaller.STATUS_FAILURE_BLOCKED:
                case PackageInstaller.STATUS_FAILURE_CONFLICT:
                case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                case PackageInstaller.STATUS_FAILURE_INVALID:
                case PackageInstaller.STATUS_FAILURE_STORAGE:
                    handleFailure(i);
                case PackageInstaller.STATUS_FAILURE_ABORTED:
                case PackageInstaller.STATUS_SUCCESS:
                default:
                    if (onSuccess != null) onSuccess.run();
                    context.unregisterReceiver(this);
            }
            latch.countDown();
        }

        private void handleFailure(Intent i) {
            int id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0);
            if (id > 0) {
                var installer = context.getPackageManager().getPackageInstaller();
                var info = installer.getSessionInfo(id);
                if (info != null) {
                    installer.abandonSession(info.getSessionId());
                }
            }
            if (context instanceof LaunchActivity) {
                ((LaunchActivity) context).showBulletin(factory -> factory.createErrorBulletin(LocaleController.formatString(R.string.UpdateFailedToInstall, i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE))));
            }
        }

        public Intent waitIntent() {
            try {
                latch.await(5, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
            return intent;
        }
    }

    public static class UpdateReceiver extends BroadcastReceiver {
        @SuppressWarnings("deprecation")
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;

            var packageName = context.getPackageName();
            var installer = context.getPackageManager().getInstallerPackageName(packageName);
            if (!packageName.equals(installer)) return;

            launchApp(context);
        }

        private void launchApp(Context context) {
            var startIntent = new Intent(context, LaunchActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)) {
                context.startActivity(startIntent);
            } else {
                showNotification(context, startIntent);
            }
        }

        private void showNotification(Context context, Intent startIntent) {
            var channel = new NotificationChannelCompat.Builder("updated", NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(LocaleController.getString(R.string.UpdateApp))
                    .setLightsEnabled(false)
                    .setVibrationEnabled(false)
                    .setSound(null, null)
                    .build();
            var notificationManager = NotificationManagerCompat.from(context);
            notificationManager.createNotificationChannel(channel);
            var pendingIntent = PendingIntent.getActivity(context, 0, startIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            notificationManager.notify(8732833,
                    new NotificationCompat.Builder(context, "updated")
                            .setSmallIcon(IconManager.getNotificationIcon())
                            .setColor(AppUtils.getNotificationColor())
                            .setShowWhen(false)
                            .setContentText(LocaleController.getString(R.string.UpdateInstalledNotification))
                            .setCategory(NotificationCompat.CATEGORY_STATUS)
                            .setContentIntent(pendingIntent)
                            .build());
        }
    }
}
