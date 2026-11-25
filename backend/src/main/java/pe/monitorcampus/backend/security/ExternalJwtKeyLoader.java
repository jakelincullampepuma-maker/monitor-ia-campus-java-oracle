package pe.monitorcampus.backend.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import tools.jackson.core.JsonToken;

/** Bounded private JWK-set reader using Nimbus. No key generation, network, bean or default material. */
public final class ExternalJwtKeyLoader {
    static final int MAX_BYTES = 65536;
    private static final Set<String> PUBLIC = Set.of("kty","kid","alg","use","n","e");
    private static final Set<String> PRIVATE = Set.of("kty","kid","alg","use","n","e","d","p","q","dp","dq","qi");

    public Rs256AcademicTokens load(JwtSigningConfiguration configuration, ExternalJwtKeySource source, Clock clock) {
        byte[] bytes = null; char[] characters = null;
        try (var input = java.util.Objects.requireNonNull(source).open()) {
            bytes = input.readNBytes(MAX_BYTES+1);
            if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new AcademicAuthConfigurationException();
            characters = SecretJson.utf8(bytes);
            try (var parser = SecretJson.factory(MAX_BYTES,4096,4,256).createParser(tools.jackson.core.ObjectReadContext.empty(),characters)) {
                if (parser.nextToken()!=JsonToken.START_OBJECT || parser.nextToken()!=JsonToken.PROPERTY_NAME
                    || !"keys".equals(parser.currentName()) || parser.nextToken()!=JsonToken.START_ARRAY)
                    throw new AcademicAuthConfigurationException();
                Map<String,RSAPublicKey> publicKeys = new HashMap<>();
                RSAPrivateKey privateKey = null;
                while (parser.nextToken()!=JsonToken.END_ARRAY) {
                    if (parser.currentToken()!=JsonToken.START_OBJECT || publicKeys.size()>=8)
                        throw new AcademicAuthConfigurationException();
                    Map<String,Object> fields = new HashMap<>();
                    while (parser.nextToken()!=JsonToken.END_OBJECT) {
                        if (parser.currentToken()!=JsonToken.PROPERTY_NAME) throw new AcademicAuthConfigurationException();
                        String name = parser.currentName();
                        if (!PRIVATE.contains(name) || parser.nextToken()!=JsonToken.VALUE_STRING)
                            throw new AcademicAuthConfigurationException();
                        fields.put(name,parser.getString());
                    }
                    if ((!fields.keySet().equals(PUBLIC) && !fields.keySet().equals(PRIVATE))
                        || !"RSA".equals(fields.get("kty")) || !"RS256".equals(fields.get("alg"))
                        || !"sig".equals(fields.get("use"))) throw new AcademicAuthConfigurationException();
                    var key = RSAKey.parse(fields);
                    if (publicKeys.putIfAbsent(key.getKeyID(),key.toRSAPublicKey())!=null)
                        throw new AcademicAuthConfigurationException();
                    if (key.isPrivate()) {
                        if (privateKey!=null || !configuration.signingKeyId().equals(key.getKeyID()))
                            throw new AcademicAuthConfigurationException();
                        privateKey = key.toRSAPrivateKey();
                    }
                }
                if (parser.nextToken()!=JsonToken.END_OBJECT || parser.nextToken()!=null || privateKey==null)
                    throw new AcademicAuthConfigurationException();
                var tokens = new Rs256AcademicTokens(configuration.policy(),clock,configuration.signingKeyId(),privateKey,publicKeys);
                // Cryptographic key-pair check, without issuing a JWT or inventing a user/session.
                var exponentKey = (RSAPrivateKey)java.security.KeyFactory.getInstance("RSA").generatePrivate(
                    new java.security.spec.RSAPrivateKeySpec(privateKey.getModulus(),privateKey.getPrivateExponent()));
                // Check both CRT parameters and the private exponent; a provider may use CRT and ignore d.
                for (var candidate : java.util.List.of(privateKey,exponentKey)) {
                    var proof = new JWSObject(new JWSHeader(JWSAlgorithm.RS256),new Payload("academic-key-pair-check"));
                    proof.sign(new RSASSASigner(candidate));
                    if (!proof.verify(new RSASSAVerifier(publicKeys.get(configuration.signingKeyId()))))
                        throw new AcademicAuthConfigurationException();
                }
                return tokens;
            }
        } catch (Exception invalid) { throw new AcademicAuthConfigurationException(); }
        finally {
            if (bytes!=null) Arrays.fill(bytes,(byte)0);
            if (characters!=null) Arrays.fill(characters,'\0');
        }
    }
}
