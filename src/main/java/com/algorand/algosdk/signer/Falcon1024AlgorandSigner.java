package com.algorand.algosdk.signer;

import com.algorand.algosdk.crypto.SaltedKeySignature;

import java.security.NoSuchAlgorithmException;

/**
 * A {@link com.algorand.algosdk.transaction.TxnSigner} backed by a Falcon-1024
 * post-quantum signing callback ({@link SaltedKeySignature#falcon1024Scheme()})
 * instead of a raw secret key. Besides signing transactions it can delegate a
 * logic signature via {@code signLogicsig}. It signs for the canonical-salt
 * address derived from the public key.
 * <p>
 * The SDK does not bundle a Falcon-1024 implementation: the caller supplies it
 * as the {@link RawSigner} callback, which receives the full domain-separated
 * signing preimage ("TX" + txn for transactions, "PQProgram" + address +
 * program for delegated logic signatures) and returns the raw detached
 * Falcon-1024 signature.
 */
public class Falcon1024AlgorandSigner extends SaltedKeyAlgorandSigner {
    /**
     * @param publicKey the Falcon-1024 public key
     * @param signer callback that returns a raw Falcon-1024 signature over the
     *               given preimage bytes
     * @throws NoSuchAlgorithmException if SHA-512/256 is unavailable
     */
    public Falcon1024AlgorandSigner(byte[] publicKey, RawSigner signer) throws NoSuchAlgorithmException {
        super(publicKey, signer, SaltedKeySignature.falcon1024Scheme());
    }
}
