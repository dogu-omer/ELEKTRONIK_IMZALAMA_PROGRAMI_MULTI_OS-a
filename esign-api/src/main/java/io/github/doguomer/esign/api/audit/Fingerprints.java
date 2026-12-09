package io.github.doguomer.esign.api.audit;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;

/** SHA-256 parmak izleri (hex). */
public final class Fingerprints {

    private Fingerprints() {}

    public static String sha256(byte[] data) {
        if (data == null) {
            return "";
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String of(X509Certificate cert) {
        if (cert == null) {
            return "";
        }
        try {
            return sha256(cert.getEncoded());
        } catch (CertificateEncodingException e) {
            return "";
        }
    }
}
