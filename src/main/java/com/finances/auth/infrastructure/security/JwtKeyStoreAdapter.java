package com.finances.auth.infrastructure.security;

import com.finances.auth.api.JwksProvider;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64;
import java.io.IOException;
import java.io.InputStream;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.UnrecoverableKeyException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class JwtKeyStoreAdapter implements JwksProvider {

  private final JwtKeyStoreProperties keyProperties;

  public JwtKeyStoreAdapter(JwtKeyStoreProperties keyProperties) {
    this.keyProperties = keyProperties;
  }

  @Override
  public Map<String, Object> publicKey() {
    try {
      KeyStore keyStore = loadKeyStore();
      Certificate certificate = keyStore.getCertificate(keyProperties.getKeypairAlias());
      RSAPublicKey rsaPublicKey = (RSAPublicKey) certificate.getPublicKey();
      List<Base64> x5cChain = List.of(encodeCertificate(certificate));

      JWK jwk =
          new RSAKey.Builder(rsaPublicKey)
              .keyID("finances_api")
              .keyUse(KeyUse.SIGNATURE)
              .algorithm(JWSAlgorithm.RS256)
              .x509CertChain(x5cChain)
              .build();

      Map<String, Object> jwkMap = jwk.toJSONObject();
      jwkMap.put("x5c", x5cChain.stream().map(Base64::toString).toList());
      jwkMap.put("x5t#S512", calculateThumbprint(rsaPublicKey));
      return jwkMap;
    } catch (KeyStoreException | NoSuchAlgorithmException | IOException | CertificateException e) {
      throw new IllegalStateException("Erro ao carregar chave pública JWT do keystore.", e);
    }
  }

  RSAPublicKey getPublicKey() {
    return (RSAPublicKey) getKeyPair().getPublic();
  }

  RSAPrivateKey getPrivateKey() {
    return (RSAPrivateKey) getKeyPair().getPrivate();
  }

  private KeyPair getKeyPair() {
    try {
      KeyStore keyStore = loadKeyStore();
      Certificate certificate = keyStore.getCertificate(keyProperties.getKeypairAlias());
      Key key =
          keyStore.getKey(
              keyProperties.getKeypairAlias(), keyProperties.getPassword().toCharArray());
      return new KeyPair(certificate.getPublicKey(), (PrivateKey) key);
    } catch (UnrecoverableKeyException
        | KeyStoreException
        | NoSuchAlgorithmException
        | IOException
        | CertificateException e) {
      throw new IllegalStateException("Erro ao carregar par de chaves RSA do keystore.", e);
    }
  }

  private KeyStore loadKeyStore()
      throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException {
    KeyStore keyStore = KeyStore.getInstance("JKS");
    try (InputStream inputStream = keyProperties.getJksLocation().getInputStream()) {
      keyStore.load(inputStream, keyProperties.getPassword().toCharArray());
    }
    return keyStore;
  }

  private static Base64 encodeCertificate(Certificate certificate)
      throws CertificateEncodingException {
    X509EncodedKeySpec x509KeySpec = new X509EncodedKeySpec(certificate.getEncoded());
    return Base64.encode(x509KeySpec.getEncoded());
  }

  private static String calculateThumbprint(PublicKey publicKey) throws NoSuchAlgorithmException {
    MessageDigest md = MessageDigest.getInstance("SHA-512");
    byte[] thumbprintBytes = md.digest(publicKey.getEncoded());
    StringBuilder thumbprint = new StringBuilder(thumbprintBytes.length * 2);
    for (byte b : thumbprintBytes) {
      thumbprint.append(String.format("%02X", b));
    }
    return thumbprint.toString();
  }
}
