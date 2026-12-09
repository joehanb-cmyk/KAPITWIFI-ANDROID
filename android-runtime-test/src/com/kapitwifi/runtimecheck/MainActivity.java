package com.kapitwifi.runtimecheck;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private TextView output;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        output = new TextView(this);
        output.setTextSize(15);
        output.setPadding(24, 24, 24, 24);
        output.setText("KapitWIFI PHP Runtime Check\n\nTesting PHP executable...");

        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        setContentView(scroll);

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final StringBuilder result = new StringBuilder();

                try {
                    String php = getApplicationInfo().nativeLibraryDir + "/libphp.so";

                    Process process = new ProcessBuilder(php, "-v")
                        .redirectErrorStream(true)
                        .start();

                    BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream())
                    );

                    String line;
                    while ((line = reader.readLine()) != null) {
                        result.append(line).append("\n");
                    }

                    int exitCode = process.waitFor();
                    result.append("\nEXIT CODE: ").append(exitCode);
                    result.append("\nPHP EXECUTION: ")
                          .append(exitCode == 0 ? "PASS" : "FAILED");

                } catch (Exception e) {
                    result.append("\nPHP EXECUTION: FAILED\n")
                          .append(e.toString());
                }

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        output.setText(
                            "KapitWIFI PHP Runtime Check\n\n" + result.toString()
                        );
                    }
                });
            }
        });

        worker.start();
    }
}
