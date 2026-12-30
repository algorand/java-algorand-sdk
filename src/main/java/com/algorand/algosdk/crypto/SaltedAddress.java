package com.algorand.algosdk.crypto;

import com.algorand.algosdk.util.Digester;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * A post-quantum (PQ) account address, derived from a post-quantum public key
 * together with the canonical salt used to derive it.
 * <p>
 * The address is SHA-512/256("PQA" + scheme + salt + publicKey), where the
 * canonical salt is the lowest byte value (0-255) whose resulting 32-byte digest
 * does not decode to an ed25519 curve point.
 */
public final class SaltedAddress implements Serializable {
    private static final byte[] PQ_ADDRESS_PREFIX = "PQA".getBytes(StandardCharsets.UTF_8);

    // ed25519 field parameters: p = 2^255 - 19, d = -121665/121666 mod p
    private static final BigInteger ED25519_P = BigInteger.valueOf(2).pow(255).subtract(BigInteger.valueOf(19));
    private static final BigInteger ED25519_D =
            BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(ED25519_P)).mod(ED25519_P);
    private static final BigInteger SQRT_EXP = ED25519_P.subtract(BigInteger.valueOf(5)).shiftRight(3); // (p - 5) / 8

    private final Address address;
    private final int salt;

    private SaltedAddress(Address address, int salt) {
        this.address = address;
        this.salt = salt;
    }

    /**
     * Derive a post-quantum account address and its canonical salt.
     * @param scheme 2-byte scheme identifier (e.g. {@link SaltedKeySignature#falcon1024Scheme()})
     * @param publicKey the scheme's public key
     * @return the derived address with its canonical salt
     * @throws IllegalArgumentException if the scheme is not exactly 2 bytes
     * @throws NoSuchAlgorithmException if SHA-512/256 is unavailable
     */
    public static SaltedAddress derive(byte[] scheme, byte[] publicKey) throws NoSuchAlgorithmException {
        checkScheme(scheme);
        Objects.requireNonNull(publicKey, "publicKey must not be null");

        // Rejection-sample the lowest salt that yields an off-curve (non-ed25519)
        // address. The probability of exhausting the range is ~2^-256.
        for (int salt = 0; salt <= 0xff; salt++) {
            byte[] candidate = digest(scheme, salt, publicKey);
            if (!isEd25519Point(candidate)) {
                return new SaltedAddress(new Address(candidate), salt);
            }
        }
        throw new IllegalStateException("no canonical salt exists for this public key and scheme");
    }

    /**
     * Derive the account address that a post-quantum signature authorizes.
     * <p>
     * Unlike an ed25519 signature, a post-quantum signature carries the scheme,
     * salt and public key of the signing account, so the address it authorizes is
     * fully determined by the signature and does not have to be supplied out of
     * band. The salt must be the canonical one for the scheme and public key, as
     * in js-algorand-sdk and py-algorand-sdk.
     * @param sksig the post-quantum signature to derive the address from
     * @return the address of the account the signature authorizes
     * @throws IllegalArgumentException if the signature's scheme is not exactly 2 bytes
     *         or its salt is not the canonical one
     * @throws NoSuchAlgorithmException if SHA-512/256 is unavailable
     */
    public static Address fromSignature(SaltedKeySignature sksig) throws NoSuchAlgorithmException {
        Objects.requireNonNull(sksig, "sksig must not be null");
        SaltedAddress derived = derive(sksig.scheme, sksig.publicKey);
        if (derived.salt != sksig.salt) {
            throw new IllegalArgumentException("invalid post-quantum signature salt: expected the canonical salt "
                    + derived.salt + ", got " + sksig.salt);
        }
        return derived.address;
    }

    private static void checkScheme(byte[] scheme) {
        if (scheme == null || scheme.length != SaltedKeySignature.SCHEME_LEN_BYTES) {
            throw new IllegalArgumentException("post-quantum scheme must be " + SaltedKeySignature.SCHEME_LEN_BYTES +
                    " bytes, got " + (scheme == null ? "null" : scheme.length));
        }
    }

    private static byte[] digest(byte[] scheme, int salt, byte[] publicKey) throws NoSuchAlgorithmException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            buf.write(PQ_ADDRESS_PREFIX);
            buf.write(scheme);
            buf.write(salt);
            buf.write(publicKey);
        } catch (IOException e) {
            throw new RuntimeException("unexpected behavior", e);
        }
        return Digester.digest(buf.toByteArray());
    }

    /**
     * Check whether 32 bytes decode to any point on the ed25519 curve.
     * <p>
     * This is the "broad" predicate used for post-quantum address derivation: it
     * returns true if the value could be interpreted as a curve point by any
     * ed25519 implementation, including small-order points, non-canonical
     * encodings, and points outside the prime-order subgroup. It deliberately
     * recognizes more encodings as curve points than libsodium's
     * crypto_core_ed25519_is_valid_point, so address derivation rejects more
     * candidate salts (matching go-algorand's crypto.IsEdwards25519Point).
     * @param encoded 32-byte value to test
     * @return true if the value decodes to an ed25519 point
     */
    public static boolean isEd25519Point(byte[] encoded) {
        if (encoded == null || encoded.length != Address.LEN_BYTES) {
            return false;
        }
        BigInteger p = ED25519_P;
        // the low 255 bits are y, interpreted little-endian; the top bit encodes
        // the sign of x, ignored here
        byte[] bigEndian = new byte[encoded.length];
        for (int i = 0; i < encoded.length; i++) {
            bigEndian[i] = encoded[encoded.length - 1 - i];
        }
        bigEndian[0] &= 0x7f;
        BigInteger y = new BigInteger(1, bigEndian).mod(p);
        BigInteger u = y.multiply(y).subtract(BigInteger.ONE).mod(p);
        BigInteger v = ED25519_D.multiply(y).multiply(y).add(BigInteger.ONE).mod(p);
        // a point exists iff x^2 = u / v has a solution (u / v is a square)
        BigInteger x = u.multiply(v.pow(3)).mod(p)
                .multiply(u.multiply(v.pow(7)).mod(p).modPow(SQRT_EXP, p)).mod(p);
        BigInteger vxx = v.multiply(x).multiply(x).mod(p);
        return vxx.equals(u) || vxx.equals(u.negate().mod(p));
    }

    /**
     * @return the derived address
     */
    public Address getAddress() {
        return this.address;
    }

    /**
     * @return the canonical salt used to derive the address (0-255)
     */
    public int getSalt() {
        return this.salt;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof SaltedAddress)) return false;
        SaltedAddress actual = (SaltedAddress) obj;
        return this.salt == actual.salt && this.address.equals(actual.address);
    }

    @Override
    public int hashCode() {
        return Objects.hash(address.toString(), salt);
    }

    @Override
    public String toString() {
        return this.address.toString();
    }
}
