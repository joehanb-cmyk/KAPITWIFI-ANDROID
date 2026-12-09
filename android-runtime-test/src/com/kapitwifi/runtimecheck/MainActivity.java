package com.kapitwifi.runtimecheck;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.FileReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {

    private static final int PORT = 18080;
    private static final String URL_LOCAL = "http://127.0.0.1:18080/admin.php?id=login";

    private TextView status;
    private WebView webView;
    private Process phpProcess;
    private File appRoot;
    private File webRoot;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        status = new TextView(this);
        status.setPadding(16, 12, 16, 12);
        status.setTextSize(14);
        status.setText("KapitWIFI: Preparing embedded PHP server...");

        webView = new WebView(this);
        webView.setWebViewClient(new WebViewClient());

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        layout.addView(status);
        layout.addView(webView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1
        ));

        setContentView(layout);

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                startPhpServer();
            }
        });
        worker.start();
    }

    private void startPhpServer() {
        try {
            appRoot = new File(getFilesDir(), "kapitwifi-runtime");
            webRoot = new File(appRoot, "mikhmon");

            File sessions = new File(appRoot, "sessions");
            File temp = new File(appRoot, "tmp");

            if (!appRoot.exists() && !appRoot.mkdirs()) {
                throw new Exception("Cannot create app runtime directory");
            }
            if (!sessions.exists() && !sessions.mkdirs()) {
                throw new Exception("Cannot create session directory");
            }
            if (!temp.exists() && !temp.mkdirs()) {
                throw new Exception("Cannot create temp directory");
            }

            // Seed original Mikhmon once. Preserve the private copy on later launches.
            if (!webRoot.exists()) {
                File seedRoot = new File(appRoot, "mikhmon-seed.tmp");
                deleteTree(seedRoot);

                if (!seedRoot.mkdirs()) {
                    throw new Exception("Cannot create Mikhmon staging directory");
                }

                copyAssetTree("mikhmon", seedRoot);

                if (!new File(seedRoot, "index.php").isFile()
                        || !new File(seedRoot, "admin.php").isFile()
                        || !new File(seedRoot, "include/config.php").isFile()
                        || !new File(seedRoot, "lib/routeros_api.class.php").isFile()) {
                    throw new Exception("Mikhmon asset copy is incomplete");
                }

                if (!seedRoot.renameTo(webRoot)) {
                    throw new Exception("Cannot activate Mikhmon private copy");
                }
            }

            if (!new File(webRoot, "index.php").isFile()
                    || !new File(webRoot, "admin.php").isFile()
                    || !new File(webRoot, "include/config.php").isFile()
                    || !new File(webRoot, "lib/routeros_api.class.php").isFile()) {
                throw new Exception("Mikhmon private installation is incomplete");
            }

            File ini = new File(appRoot, "php.ini");
            writePhpIni(ini, sessions, temp);

            File php = new File(
                getApplicationInfo().nativeLibraryDir, "libphp.so"
            );
            if (!php.exists()) {
                throw new Exception("Bundled PHP executable not found");
            }
            php.setExecutable(true, true);

            File log = new File(appRoot, "php-server.log");

            ProcessBuilder builder = new ProcessBuilder(
                php.getAbsolutePath(),
                "-c", ini.getAbsolutePath(),
                "-S", "127.0.0.1:" + PORT,
                "-t", webRoot.getAbsolutePath()
            );

            builder.directory(webRoot);
            builder.redirectErrorStream(true);
            builder.redirectOutput(log);
            builder.environment().put("TMPDIR", temp.getAbsolutePath());

            phpProcess = builder.start();

            boolean ready = false;
            long deadline = System.currentTimeMillis() + 20000;

            while (System.currentTimeMillis() < deadline) {
                if (!phpProcess.isAlive()) {
                    throw new Exception("PHP server exited: " + readLog(log));
                }

                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection)
                        new URL(URL_LOCAL).openConnection();
                    connection.setConnectTimeout(500);
                    connection.setReadTimeout(500);
                    connection.setRequestMethod("GET");

                    int response = connection.getResponseCode();
                    if (response == 200) {
                        ready = true;
                        break;
                    }
                } catch (Exception ignored) {
                } finally {
                    if (connection != null) connection.disconnect();
                }

                Thread.sleep(250);
            }

            if (!ready) {
                throw new Exception("PHP server startup timeout: " + readLog(log));
            }

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    status.setText("KAPITWIFI READY  |  MIKHMON V3");
                    webView.loadUrl(URL_LOCAL);
                }
            });

        } catch (final Exception error) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    status.setText(
                        "PHP SERVER FAILED\n\n" + error.toString()
                    );
                }
            });
        }
    }

    private void deleteTree(File target) throws Exception {
        if (target == null || !target.exists()) return;

        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteTree(child);
                }
            }
        }

        if (!target.delete()) {
            throw new Exception("Cannot clean temporary seed path");
        }
    }

    private void writePhpIni(File ini, File sessions, File temp)
        throws Exception {

        String content =
            "memory_limit=256M\n" +
            "date.timezone=Asia/Manila\n" +
            "short_open_tag=0\n" +
            "display_errors=1\n" +
            "display_startup_errors=1\n" +
            "log_errors=1\n" +
            "error_log=\"" + new File(appRoot, "php-errors.log").getAbsolutePath() + "\"\n" +
            "session.save_path=\"" + sessions.getAbsolutePath() + "\"\n" +
            "upload_tmp_dir=\"" + temp.getAbsolutePath() + "\"\n" +
            "sys_temp_dir=\"" + temp.getAbsolutePath() + "\"\n" +
            "upload_max_filesize=2M\n" +
            "post_max_size=8M\n" +
            "max_execution_time=120\n" +
            "expose_php=0\n";

        FileOutputStream output = new FileOutputStream(ini);
        output.write(content.getBytes("UTF-8"));
        output.close();
    }

    private void copyAssetTree(String assetPath, File destination)
        throws Exception {

        String[] children = getAssets().list(assetPath);

        if (children == null || children.length == 0) {
            InputStream input = getAssets().open(assetPath);
            File parent = destination.getParentFile();
            if (parent != null) parent.mkdirs();

            FileOutputStream output = new FileOutputStream(destination);
            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            output.close();
            input.close();
            return;
        }

        if (!destination.exists() && !destination.mkdirs()) {
            throw new Exception("Cannot create " + destination);
        }

        for (String child : children) {
            copyAssetTree(
                assetPath + "/" + child,
                new File(destination, child)
            );
        }
    }

    private String readLog(File log) {
        if (log == null || !log.exists()) return "(no PHP log)";
        StringBuilder result = new StringBuilder();

        try {
            BufferedReader reader = new BufferedReader(new FileReader(log));
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line).append("\n");
            }
            reader.close();
        } catch (Exception ignored) {
        }

        return result.toString();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }

        if (phpProcess != null) {
            phpProcess.destroy();
        }

        super.onDestroy();
    }
}
