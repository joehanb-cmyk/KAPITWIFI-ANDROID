package com.kapitwifi.runtimecheck;

import android.app.Activity;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import java.net.InetSocketAddress;
import java.net.Socket;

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

    // STARTUP_GATE_PATCH
    private LinearLayout rootLayout;
    private LinearLayout configPanel;
    private EditText ssidInput;
    private EditText routerInput;
    private EditText apiPortInput;
    private boolean startupRunning = false;
    private static final int WIFI_PERMISSION_REQUEST = 4102;
    private static final String PREFS = "kapitwifi_startup";
    // END STARTUP_GATE_PATCH


    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);

        status = new TextView(this);
        status.setPadding(20, 18, 20, 18);
        status.setTextSize(16);
        status.setText("KapitWIFI startup initialization");

        webView = new WebView(this);
        webView.setVisibility(View.GONE);
        webView.setWebViewClient(new WebViewClient());

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        rootLayout.addView(status);
        rootLayout.addView(webView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1
        ));

        setContentView(rootLayout);
        showStartupScreen();
    }

    // STARTUP_GATE_PATCH
    private void showStartupScreen() {
        configPanel = new LinearLayout(this);
        configPanel.setOrientation(LinearLayout.VERTICAL);
        configPanel.setPadding(20, 12, 20, 20);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        TextView heading = new TextView(this);
        heading.setText("MIKHMON NETWORK SETUP");
        heading.setTextSize(19);
        configPanel.addView(heading);

        ssidInput = new EditText(this);
        ssidInput.setSingleLine(true);
        ssidInput.setHint("Expected Wi-Fi SSID");
        ssidInput.setText(prefs.getString("ssid", ""));
        configPanel.addView(ssidInput);

        routerInput = new EditText(this);
        routerInput.setSingleLine(true);
        routerInput.setHint("MikroTik Router IP (example: 192.168.1.1)");
        routerInput.setInputType(InputType.TYPE_CLASS_TEXT);
        routerInput.setText(prefs.getString("router", ""));
        configPanel.addView(routerInput);

        apiPortInput = new EditText(this);
        apiPortInput.setSingleLine(true);
        apiPortInput.setHint("RouterOS API port (default 8728)");
        apiPortInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        apiPortInput.setText(prefs.getString("api_port", "8728"));
        configPanel.addView(apiPortInput);

        Button startButton = new Button(this);
        startButton.setText("SAVE CONFIGURATION & CHECK");
        startButton.setOnClickListener(v -> startInitialization());
        configPanel.addView(startButton);

        rootLayout.addView(configPanel, 1);
        status.setText("Enter your Wi-Fi and MikroTik router settings.");
    }

    private boolean hasWifiPermissions() {
        return checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestWifiPermissions() {
        requestPermissions(new String[] {
            Manifest.permission.ACCESS_FINE_LOCATION
        }, WIFI_PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == WIFI_PERMISSION_REQUEST) {
            if (hasWifiPermissions()) {
                startInitialization();
            } else {
                setStartupFailure(
                    "Location permission is required to verify the Wi-Fi SSID."
                );
            }
        }
    }

    private void startInitialization() {
        if (startupRunning) return;

        final String expectedSsid = ssidInput.getText().toString().trim();
        final String routerIp = routerInput.getText().toString().trim();
        final String portText = apiPortInput.getText().toString().trim();

        int apiPort;
        try {
            apiPort = Integer.parseInt(portText);
        } catch (Exception e) {
            setStartupFailure("Invalid API port. Use 8728 by default.");
            return;
        }

        if (expectedSsid.isEmpty() || !isValidIpv4(routerIp)
                || apiPort < 1 || apiPort > 65535) {
            setStartupFailure(
                "Please enter a valid Wi-Fi SSID, IPv4 router address, and API port."
            );
            return;
        }

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString("ssid", expectedSsid)
            .putString("router", routerIp)
            .putString("api_port", String.valueOf(apiPort))
            .apply();

        if (!hasWifiPermissions()) {
            status.setText("Requesting Wi-Fi permission...");
            requestWifiPermissions();
            return;
        }

        startupRunning = true;
        status.setText("Checking Wi-Fi connection...");

        Thread worker = new Thread(() -> {
            try {
                ConnectivityManager cm = (ConnectivityManager)
                    getSystemService(CONNECTIVITY_SERVICE);

                Network wifiNetwork = null;

                Network activeNetwork = cm.getActiveNetwork();
                if (activeNetwork != null) {
                    NetworkCapabilities activeCaps =
                        cm.getNetworkCapabilities(activeNetwork);

                    if (activeCaps != null
                            && activeCaps.hasTransport(
                                NetworkCapabilities.TRANSPORT_WIFI)) {
                        wifiNetwork = activeNetwork;
                    }
                }

                if (wifiNetwork == null) {
                    for (Network candidate : cm.getAllNetworks()) {
                        NetworkCapabilities candidateCaps =
                            cm.getNetworkCapabilities(candidate);

                        if (candidateCaps != null
                                && candidateCaps.hasTransport(
                                    NetworkCapabilities.TRANSPORT_WIFI)) {
                            wifiNetwork = candidate;
                            break;
                        }
                    }
                }

                if (wifiNetwork == null) {
                    throw new Exception("Not connected to a Wi-Fi network.");
                }

                LocationManager lm = (LocationManager)
                    getSystemService(LOCATION_SERVICE);

                if (Build.VERSION.SDK_INT >= 28 && !lm.isLocationEnabled()) {
                    throw new Exception(
                        "Enable Android Location services to read the Wi-Fi SSID."
                    );
                }

                WifiManager wifi = (WifiManager)
                    getApplicationContext().getSystemService(WIFI_SERVICE);

                if (wifi == null || wifi.getConnectionInfo() == null) {
                    throw new Exception("Unable to read current Wi-Fi information.");
                }

                String actualSsid = wifi.getConnectionInfo().getSSID();
                if (actualSsid == null) {
                    throw new Exception("Current Wi-Fi SSID is unavailable.");
                }

                actualSsid = actualSsid.replace("\"", "").trim();

                if (actualSsid.isEmpty()
                        || actualSsid.equalsIgnoreCase("<unknown ssid>")) {
                    throw new Exception(
                        "Android cannot identify the connected Wi-Fi SSID."
                    );
                }

                if (!expectedSsid.equals(actualSsid)) {
                    throw new Exception(
                        "Wi-Fi SSID mismatch. Connected: " + actualSsid
                        + " | Expected: " + expectedSsid
                    );
                }

                updateStartupStatus("Wi-Fi SSID verified. Checking MikroTik API...");

                Socket socket = wifiNetwork.getSocketFactory().createSocket();
                try {
                    socket.connect(
                        new InetSocketAddress(routerIp, apiPort), 4000
                    );
                } finally {
                    try { socket.close(); } catch (Exception ignored) {}
                }

                updateStartupStatus(
                    "Router API port reachable. Starting embedded PHP..."
                );

                startPhpServer();

            } catch (final Exception error) {
                setStartupFailure(
                    "STARTUP CHECK FAILED\n\n" + error.getMessage()
                );
            }
        });

        worker.start();
    }

    private boolean isValidIpv4(String ip) {
        String[] parts = ip.split("\\.", -1);
        if (parts.length != 4) return false;

        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) return false;
            try {
                int value = Integer.parseInt(part);
                if (value < 0 || value > 255) return false;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private void updateStartupStatus(final String message) {
        runOnUiThread(() -> status.setText(message));
    }

    private void setStartupFailure(final String message) {
        runOnUiThread(() -> {
            startupRunning = false;
            status.setText(message + "\n\nCheck your settings and tap SAVE CONFIGURATION & CHECK to retry.");
        });
    }
    // END STARTUP_GATE_PATCH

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
                    startupRunning = false;
                    configPanel.setVisibility(View.GONE);
                    webView.setVisibility(View.VISIBLE);
                    status.setText("KAPITWIFI READY  |  MIKHMON V3");
                    webView.loadUrl(URL_LOCAL);
                }
            });

        } catch (final Exception error) {
            // Stop an incomplete PHP server before allowing Retry.
            if (phpProcess != null) {
                try {
                    phpProcess.destroy();
                    if (!phpProcess.waitFor(
                            2, java.util.concurrent.TimeUnit.SECONDS)) {
                        phpProcess.destroyForcibly();
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    phpProcess.destroyForcibly();
                }
                phpProcess = null;
            }

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    startupRunning = false;
                    configPanel.setVisibility(View.VISIBLE);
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
