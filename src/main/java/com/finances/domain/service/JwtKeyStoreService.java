package com.finances.domain.service;

import com.finances.common.properties.JwtKeyStoreProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64;
import java.io.IOException;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

// TODO refatorar, codigo ta todo cagado, mas funciona minimamente bem

@Service
public class JwtKeyStoreService {

  private JwtKeyStoreProperties keyProperties;

  @Autowired
  public JwtKeyStoreService(JwtKeyStoreProperties keyProperties) {
    this.keyProperties = keyProperties;
  }

  public Map<String, Object> publicKey() {
    try {

      KeyStore keyStore = KeyStore.getInstance("JKS");
      keyStore.load(
          keyProperties.getJksLocation().getInputStream(),
          keyProperties.getPassword().toCharArray());

      Certificate certificate = keyStore.getCertificate(keyProperties.getKeypairAlias());

      X509EncodedKeySpec x509KeySpec = new X509EncodedKeySpec(certificate.getEncoded());
      Base64 x5c = Base64.encode(x509KeySpec.getEncoded());

      List<Base64> listX5c = new ArrayList<>();
      listX5c.add(x5c);

      List<String> conteudo = listX5c.stream().map(Base64::toString).toList();

      JWK jwk =
          new RSAKey.Builder((RSAPublicKey) certificate.getPublicKey())
              .keyID("finances_api")
              .keyUse(KeyUse.SIGNATURE)
              .algorithm(JWSAlgorithm.RS256)
              .x509CertChain(listX5c)
              .build();

      Map<String, Object> jwkMap = jwk.toJSONObject();

      jwkMap.put("x5c", conteudo);
      jwkMap.put("x5t#S512", calculateThumbprint((RSAPublicKey) certificate.getPublicKey()));

      return jwkMap;

    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static String calculateThumbprint(PublicKey publicKey) throws Exception {
    byte[] publicKeyBytes = publicKey.getEncoded();

    MessageDigest md = MessageDigest.getInstance("SHA-512");
    byte[] thumbprintBytes = md.digest(publicKeyBytes);

    StringBuilder thumbprint = new StringBuilder();
    for (byte b : thumbprintBytes) {
      thumbprint.append(String.format("%02X", b));
    }

    return thumbprint.toString();
  }

  //    RSAPublicKey publicKey, RSAPrivateKey privateKey

  @SneakyThrows
  public RSAPublicKey getPublicKey() {
    return (RSAPublicKey) getKeyPair().getPublic();
  }

  public RSAPrivateKey getPrivateKey() {
    try {
      return (RSAPrivateKey) getKeyPair().getPrivate();
    } catch (UnrecoverableKeyException
        | KeyStoreException
        | NoSuchAlgorithmException
        | IOException
        | CertificateException e) {
      throw new RuntimeException(e);
    }
  }

  public KeyPair getKeyPair()
      throws UnrecoverableKeyException,
          KeyStoreException,
          NoSuchAlgorithmException,
          IOException,
          CertificateException {

    KeyStore keyStore = KeyStore.getInstance("JKS");
    keyStore.load(
        keyProperties.getJksLocation().getInputStream(), keyProperties.getPassword().toCharArray());

    Certificate certificate = keyStore.getCertificate(keyProperties.getKeypairAlias());

    Key key =
        (PrivateKey)
            keyStore.getKey(
                this.keyProperties.getKeypairAlias(),
                this.keyProperties.getPassword().toCharArray());

    PublicKey publicKey = certificate.getPublicKey();

    return new KeyPair(publicKey, (PrivateKey) key);
  }
}
