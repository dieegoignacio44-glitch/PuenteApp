package com.example.puenteapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    private EditText etCorreo, etPassword;
    private Button btnLogin, btnRegister;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();

        etCorreo = findViewById(R.id.etCorreo);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);

        // Multimedia: animación de entrada del logo
        ImageView ivLogo = findViewById(R.id.ivLogo);
        Animation aparecer = AnimationUtils.loadAnimation(this, R.anim.aparecer);
        ivLogo.startAnimation(aparecer);

        btnLogin.setOnClickListener(v -> iniciarSesion());
        btnRegister.setOnClickListener(v -> registrarUsuario());
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            irAMain();
        }
    }

    private boolean validarCampos(String correo, String password) {
        if (TextUtils.isEmpty(correo)) {
            etCorreo.setError("Ingresa tu correo");
            etCorreo.requestFocus();
            return false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.setError("Formato de correo inválido (ej: juan@gmail.com)");
            etCorreo.requestFocus();
            return false;
        }
        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Ingresa tu contraseña");
            etPassword.requestFocus();
            return false;
        }
        if (password.length() < 6) {
            etPassword.setError("La contraseña debe tener al menos 6 caracteres");
            etPassword.requestFocus();
            return false;
        }
        return true;
    }

    private void iniciarSesion() {
        String correo = etCorreo.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (!validarCampos(correo, password)) {
            return;
        }

        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión a internet. Revisa tu red.", Toast.LENGTH_LONG).show();
            return;
        }

        btnLogin.setEnabled(false);
        mAuth.signInWithEmailAndPassword(correo, password)
                .addOnSuccessListener(authResult -> {
                    Toast.makeText(this, "Inicio de sesión exitoso", Toast.LENGTH_SHORT).show();
                    irAMain();
                })
                .addOnFailureListener(e -> {
                    btnLogin.setEnabled(true);
                    Toast.makeText(this, mensajeError(e), Toast.LENGTH_LONG).show();
                });
    }

    private void registrarUsuario() {
        String correo = etCorreo.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (!validarCampos(correo, password)) {
            return;
        }

        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión a internet. Revisa tu red.", Toast.LENGTH_LONG).show();
            return;
        }

        btnRegister.setEnabled(false);
        mAuth.createUserWithEmailAndPassword(correo, password)
                .addOnSuccessListener(authResult -> {
                    Toast.makeText(this, "Usuario registrado correctamente", Toast.LENGTH_SHORT).show();
                    irAMain();
                })
                .addOnFailureListener(e -> {
                    btnRegister.setEnabled(true);
                    Toast.makeText(this, mensajeError(e), Toast.LENGTH_LONG).show();
                });
    }

    /** Traduce los errores de Firebase a mensajes claros para el usuario. */
    private String mensajeError(Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "Sin conexión a internet. Revisa tu red e intenta de nuevo.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "Ese correo ya está registrado. Inicia sesión.";
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "La contraseña es muy débil (mínimo 6 caracteres).";
        }
        if (e instanceof FirebaseAuthInvalidUserException) {
            return "No existe una cuenta con ese correo.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Correo o contraseña incorrectos.";
        }
        return "Error: " + e.getMessage();
    }

    private void irAMain() {
        Intent intent = new Intent(LoginActivity.this, PanelActivity.class);
        startActivity(intent);
        finish();
    }
}