package ao.unitelvpn.app;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import com.wireguard.android.backend.*;
import com.wireguard.config.Config;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private TextView status;
    private Config config;
    private GoBackend backend;
    private final ExecutorService executor =
        Executors.newSingleThreadExecutor();

    private static final int PICK_CONFIG = 10;
    private static final int VPN_PERMISSION = 11;

    private final Tunnel tunnel = new Tunnel() {
        public String getName() {
            return "UNITEL-VPN";
        }

        public void onStateChange(State state) {
            runOnUiThread(() ->
                status.setText("Estado: " + state)
            );
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        backend = new GoBackend(this);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);

        TextView title = new TextView(this);
        title.setText("UNITEL VPN");
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        status = new TextView(this);
        status.setText("Estado: Desligado");
        status.setTextSize(18);
        layout.addView(status);

        Button importar = new Button(this);
        importar.setText("IMPORTAR CONFIGURAÇÃO");
        importar.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, PICK_CONFIG);
        });
        layout.addView(importar);

        Button ligar = new Button(this);
        ligar.setText("LIGAR VPN");
        ligar.setOnClickListener(v -> pedirPermissao());
        layout.addView(ligar);

        Button desligar = new Button(this);
        desligar.setText("DESLIGAR VPN");
        desligar.setOnClickListener(v -> desligarVPN());
        layout.addView(desligar);

        setContentView(layout);
    }

    private void pedirPermissao() {
        if (config == null) {
            Toast.makeText(this,
                "Importa primeiro uma configuração WireGuard",
                Toast.LENGTH_LONG).show();
            return;
        }

        Intent intent = VpnService.prepare(this);

        if (intent != null) {
            startActivityForResult(intent, VPN_PERMISSION);
        } else {
            ligarVPN();
        }
    }

    private void ligarVPN() {
        status.setText("Estado: A ligar...");
        executor.execute(() -> {
            try {
                backend.setState(tunnel, Tunnel.State.UP, config);
            } catch (Exception e) {
                runOnUiThread(() ->
                    status.setText("Falha na ligação")
                );
            }
        });
    }

    private void desligarVPN() {
        executor.execute(() -> {
            try {
                backend.setState(tunnel, Tunnel.State.DOWN, null);
            } catch (Exception e) {
                runOnUiThread(() ->
                    status.setText("Erro ao desligar")
                );
            }
        });
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        try {
            if (requestCode == PICK_CONFIG &&
                resultCode == RESULT_OK && data != null) {

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        getContentResolver().openInputStream(data.getData())
                    )
                );

                config = Config.parse(reader);
                reader.close();

                status.setText("Configuração importada");

            } else if (requestCode == VPN_PERMISSION &&
                resultCode == RESULT_OK) {
                ligarVPN();
            }
        } catch (Exception e) {
            status.setText("Configuração inválida");
        }
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
