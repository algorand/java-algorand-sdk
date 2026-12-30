package com.algorand.algosdk.transaction;

import com.algorand.algosdk.crypto.Address;
import com.algorand.algosdk.crypto.LogicsigSignature;
import com.algorand.algosdk.crypto.MultisigSignature;
import com.algorand.algosdk.crypto.SaltedKeySignature;
import com.algorand.algosdk.crypto.Signature;
import com.fasterxml.jackson.annotation.*;

import java.io.IOException;
import java.io.Serializable;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * A serializable convenience type for packaging transactions with their signatures.
 */
@JsonPropertyOrder(alphabetic=true)
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class SignedTransaction implements Serializable {
    @JsonProperty("txn")
    public Transaction tx = new Transaction();
    @JsonProperty("sig")
    public Signature sig = new Signature(); // can be null
    @JsonProperty("msig")
    public MultisigSignature mSig = new MultisigSignature();
    @JsonProperty("lsig")
    public LogicsigSignature lSig = new LogicsigSignature();
    @JsonProperty("pqsig")
    public SaltedKeySignature skSig = new SaltedKeySignature();
    @JsonProperty("sgnr")
    public void authAddr(byte[] sigAddr) throws NoSuchAlgorithmException {
        this.authAddr = new Address(sigAddr);
    }
    public Address authAddr = new Address();

    @JsonIgnore
    public String transactionID = "";

    public SignedTransaction(
        Transaction tx, Signature sig, MultisigSignature mSig, LogicsigSignature lSig, String transactionID
    ) {
        this.tx = Objects.requireNonNull(tx, "tx must not be null");
        this.mSig = Objects.requireNonNull(mSig, "mSig must not be null");
        this.sig = Objects.requireNonNull(sig, "sig must not be null");
        this.lSig = Objects.requireNonNull(lSig, "lSig must not be null");
        this.transactionID = Objects.requireNonNull(transactionID, "txID must not be null");
    }

    public SignedTransaction(Transaction tx, Signature sig) throws IOException, NoSuchAlgorithmException {
        this(tx, sig, new MultisigSignature(), new LogicsigSignature(), tx.txID());
    }

    public SignedTransaction(Transaction tx, Signature sig, String txId) {
        this(tx, sig, new MultisigSignature(), new LogicsigSignature(), txId);
    }

    public SignedTransaction(Transaction tx, MultisigSignature mSig) throws IOException, NoSuchAlgorithmException {
        this(tx, new Signature(), mSig, new LogicsigSignature(), tx.txID());
    }

    public SignedTransaction(Transaction tx, MultisigSignature mSig, String txId) {
        this(tx, new Signature(), mSig, new LogicsigSignature(), txId);
    }

    public SignedTransaction(Transaction tx, LogicsigSignature lSig) throws IOException, NoSuchAlgorithmException {
        this(tx, new Signature(), new MultisigSignature(), lSig, tx.txID());
    }

    public SignedTransaction(Transaction tx, LogicsigSignature lSig, String txId) {
        this(tx, new Signature(), new MultisigSignature(), lSig, txId);
    }

    public SignedTransaction(Transaction tx, SaltedKeySignature skSig) throws IOException, NoSuchAlgorithmException {
        this(tx, skSig, tx.txID());
    }

    public SignedTransaction(Transaction tx, SaltedKeySignature skSig, String txId) {
        this(tx, new Signature(), new MultisigSignature(), new LogicsigSignature(), txId);
        this.skSig = Objects.requireNonNull(skSig, "skSig must not be null");
    }

    private SignedTransaction() {
    }

    /**
     * Set the auth address (rekeyed signer) for this transaction. "Not rekeyed" is
     * represented as an empty auth address: setting an auth address equal to the
     * transaction sender is a redundant no-op that nodes reject, so it is
     * normalized to empty here. Passing null also clears the auth address.
     */
    public SignedTransaction authAddr(Address authAddr) {
        if (authAddr == null || authAddr.equals(this.tx.sender)) {
            this.authAddr = new Address();
        } else {
            this.authAddr = authAddr;
        }
        return this;
    }

    @JsonCreator
    public SignedTransaction(
            @JsonProperty("txn") Transaction tx,
            @JsonProperty("sig") byte[] sig,
            @JsonProperty("msig") MultisigSignature mSig,
            @JsonProperty("lsig") LogicsigSignature lSig,
            @JsonProperty("pqsig") SaltedKeySignature skSig,
            @JsonProperty("sgnr") byte[] authAddr
    ) {
        if (tx != null) this.tx = tx;
        if (sig != null) this.sig = new Signature(sig);
        if (mSig != null) this.mSig = mSig;
        if (lSig != null) this.lSig = lSig;
        if (skSig != null) this.skSig = skSig;
        if (authAddr != null) this.authAddr = new Address(authAddr);
        // don't recover the txid yet
    }

    public SignedTransaction(
            Transaction tx,
            byte[] sig,
            MultisigSignature mSig,
            LogicsigSignature lSig,
            byte[] authAddr
    ) {
        this(tx, sig, mSig, lSig, null, authAddr);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof SignedTransaction) {
            SignedTransaction actual = (SignedTransaction) obj;
            if (!tx.equals(actual.tx)) return false;
            if (!sig.equals(actual.sig)) return false;
            if (!lSig.equals(actual.lSig)) return false;
            if (!skSig.equals(actual.skSig)) return false;
            if (!authAddr.equals(actual.authAddr)) return false;
            return this.mSig.equals(actual.mSig);
        } else {
            return false;
        }
    }
}
