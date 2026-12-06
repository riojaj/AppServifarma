package com.example.proyecto.app.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cifra en reposo las credenciales sensibles (por ejemplo la contraseña SMTP)
 * usando AES-GCM. La clave se toma de la variable de entorno
 * SERVIFARMA_CREDENCIALES_KEY. Si no existe, se guarda el valor tal cual y se
 * deja una advertencia en el log, según lo solicitado en RF40.
 */
@Component
@Slf4j
public class CredencialCifrador {

    private static final String PREFIJO_CIFRADO = "enc:";
    private static final String TRANSFORMACION = "AES/GCM/NoPadding";
    private static final String ALGORITMO_LLAVE = "AES";
    private static final int LONGITUD_IV = 12;
    private static final int LONGITUD_TAG_BITS = 128;

    private final SecretKeySpec clave;
    private final SecureRandom random = new SecureRandom();

    public CredencialCifrador(
            @Value("${SERVIFARMA_CREDENCIALES_KEY:}") String claveEntorno) {
        if (claveEntorno == null || claveEntorno.isBlank()) {
            this.clave = null;
            log.warn("SERVIFARMA_CREDENCIALES_KEY no está definida: las credenciales SMTP "
                    + "se guardarán sin cifrar en reposo. Define la variable en producción.");
        } else {
            this.clave = new SecretKeySpec(derivarClave(claveEntorno), ALGORITMO_LLAVE);
        }
    }

    public boolean estaDisponible() {
        return clave != null;
    }

    public String cifrar(String valorClaro) {
        if (valorClaro == null || valorClaro.isBlank()) {
            return valorClaro;
        }
        if (clave == null) {
            log.warn("No se cifró una credencial porque SERVIFARMA_CREDENCIALES_KEY no está definida");
            return valorClaro;
        }
        try {
            byte[] iv = new byte[LONGITUD_IV];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMACION);
            cipher.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(LONGITUD_TAG_BITS, iv));
            byte[] cifrado = cipher.doFinal(valorClaro.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cifrado.length);
            buffer.put(iv);
            buffer.put(cifrado);
            return PREFIJO_CIFRADO + Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException e) {
            log.error("No se pudo cifrar la credencial SMTP", e);
            throw new IllegalStateException("No se pudo cifrar la credencial SMTP");
        }
    }

    public String descifrar(String valorAlmacenado) {
        if (valorAlmacenado == null || valorAlmacenado.isBlank()) {
            return valorAlmacenado;
        }
        if (!valorAlmacenado.startsWith(PREFIJO_CIFRADO)) {
            return valorAlmacenado;
        }
        if (clave == null) {
            log.error("Se encontró una credencial cifrada pero SERVIFARMA_CREDENCIALES_KEY no está definida");
            return null;
        }
        try {
            byte[] datos = Base64.getDecoder().decode(valorAlmacenado.substring(PREFIJO_CIFRADO.length()));
            if (datos.length <= LONGITUD_IV) {
                log.error("La credencial cifrada tiene un formato inválido");
                return null;
            }
            ByteBuffer buffer = ByteBuffer.wrap(datos);
            byte[] iv = new byte[LONGITUD_IV];
            buffer.get(iv);
            byte[] cifrado = new byte[buffer.remaining()];
            buffer.get(cifrado);
            Cipher cipher = Cipher.getInstance(TRANSFORMACION);
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(LONGITUD_TAG_BITS, iv));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.error("No se pudo descifrar la credencial SMTP. Verifique SERVIFARMA_CREDENCIALES_KEY");
            return null;
        }
    }

    private byte[] derivarClave(String claveEntorno) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(claveEntorno.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo derivar la clave de cifrado", e);
        }
    }
}
