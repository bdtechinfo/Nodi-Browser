import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;

/**
 * Reads a Base64-encoded PKCS#8 RSA private key from stdin (in memory only,
 * never written to disk or printed) and signs the file at args[0], writing
 * the raw RSA-SHA256 signature to args[1].
 */
public class SignUpdate {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Usage: SignUpdate <input-zip> <output-sig>");
        byte[] keyB64 = System.in.readAllBytes();
        byte[] pkcs8 = Base64.getMimeDecoder().decode(keyB64);
        Arrays.fill(keyB64, (byte) 0);
        try {
            PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(key);
            sig.update(Files.readAllBytes(Path.of(args[0])));
            Files.write(Path.of(args[1]), sig.sign());
        } finally {
            Arrays.fill(pkcs8, (byte) 0);
        }
    }
}
