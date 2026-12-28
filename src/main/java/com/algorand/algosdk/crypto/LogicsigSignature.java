package com.algorand.algosdk.crypto;

import com.algorand.algosdk.util.Digester;

import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import org.apache.commons.codec.binary.Base64;

/**
 * Serializable logicsig class.
 * LogicsigSignature is constructed from a program and optional arguments.
 * Signature sig and MultisigSignature msig property are available for modification by its clients.
 * <p>
 * LogicsigSignature cannot sign transactions in all cases.  Instead, use LogicSigAccount as a safe, general purpose signing mechanism.  Since LogicSig does not track the provided signature's public key, LogicSig cannot sign transactions when delegated to a non-multisig account _and_ the sender is not the delegating account.
 */
@JsonPropertyOrder(alphabetic = true)
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class LogicsigSignature {
    @JsonIgnore
    private static final byte[] LOGIC_PREFIX = ("Program").getBytes(StandardCharsets.UTF_8);
    @JsonIgnore
    private static final byte[] MULTISIG_PROGRAM_PREFIX = ("MsigProgram").getBytes(StandardCharsets.UTF_8);
    @JsonIgnore
    private static final byte[] PQ_PROGRAM_PREFIX = ("PQProgram").getBytes(StandardCharsets.UTF_8);
    @JsonIgnore
    private static final String SIGN_ALGO = "EdDSA";

    @JsonProperty("l")
    public final byte[] logic;
    @JsonProperty("arg")
    public final List<byte[]> args;
    @JsonProperty("sig")
    public Signature sig;
    @JsonProperty("msig")
    public MultisigSignature msig;
    @JsonProperty("lmsig")
    public MultisigSignature lmsig;
    @JsonProperty("pqsig")
    public SaltedKeySignature sksig;


    private static boolean isAsciiPrintable(final byte symbol) {
        // linebreak existence check in program byte
        boolean isBreakLine = symbol == '\n';
        // printable ascii between range 32 (space) and 126 (tilde ~)
        boolean isStdPrintable = symbol >= ' ' && symbol <= '~';
        return isBreakLine || isStdPrintable;
    }

    private static boolean isAsciiPrintable(final byte[] program) {
        for (byte b : program) {
            if (!isAsciiPrintable(b))
                return false;
        }
        return true;
    }

    /**
     * Performs heuristic program validation:
     * check if passed in bytes are Algorand address or is B64 encoded, rather than Teal bytes
     * @param program
     */
    private static void sanityCheckProgram(final byte[] program) {
        if (program == null || program.length == 0)
            throw new IllegalArgumentException("empty program");
        // in any case, if a slice of "program-bytes" is full of ASCII printable,
        // then the slice of bytes can't be Teal program bytes.
        // need to check what possible kind of bytes are passed in.
        if (isAsciiPrintable(program)) {
            // maybe the bytes passed in are representing an Algorand address
            boolean isAddress = false;
            try {
                new Address(new String(program));
                isAddress = true;
            } catch (NoSuchAlgorithmException | IllegalArgumentException e) {
                // if exception is IllegalArgException, it means bytes are not Algorand address
                if (e instanceof NoSuchAlgorithmException)
                    throw new IllegalArgumentException("cannot check if program bytes are Algorand address" + e);
            }
            if (isAddress)
                throw new IllegalArgumentException("requesting program bytes, get Algorand address");

            // or maybe these bytes are some B64 encoded bytes representation
            if (Base64.isBase64(program))
                throw new IllegalArgumentException("program should not be b64 encoded");

            // can't further analyze, but it is more than just B64 encoding at this point
            throw new IllegalArgumentException(
                    "program bytes are all ASCII printable characters, not looking like Teal byte code"
            );
        }
    }

    @JsonCreator
    public LogicsigSignature(
        @JsonProperty("l") byte[] logic,
        @JsonProperty("arg") List<byte[]> args,
        @JsonProperty("sig") byte[] sig,
        @JsonProperty("msig") MultisigSignature msig,
        @JsonProperty("lmsig") MultisigSignature lmsig,
        @JsonProperty("pqsig") SaltedKeySignature sksig
    ) {
        this.logic = Objects.requireNonNull(logic, "program must not be null");
        this.args = args;

        sanityCheckProgram(this.logic);

        if (sig != null) this.sig = new Signature(sig);
        this.msig = msig;
        this.lmsig = lmsig;
        this.sksig = sksig;
    }

    public LogicsigSignature(
        byte[] logic,
        List<byte[]> args,
        byte[] sig,
        MultisigSignature msig,
        MultisigSignature lmsig
    ) {
        this(logic, args, sig, msig, lmsig, null);
    }

    /**
     * Unsigned logicsig object.
     * @param logicsig
     */
    public LogicsigSignature(byte[] logicsig) {
        this(logicsig, null);
    }

    /**
     * Unsigned logicsig object, and its arguments.
     * @param logicsig
     * @param args
     */
    public LogicsigSignature(byte[] logicsig, List<byte[]> args) {
        this(logicsig, args, null, null, null);
    }

    /**
     * Uninitialized object used for serializer to ignore default values.
     */
    public LogicsigSignature() {
        this.logic = null;
        this.args = null;
    }

    /**
     * Returns the number of signatures (sig, msig, lmsig, sksig) on this LogicSig.
     * At most one of these should be present.
     * @return the number of signature types present
     */
    public int sigCount() {
        int count = 0;
        if (this.sig != null) count++;
        if (this.msig != null) count++;
        if (this.lmsig != null) count++;
        if (this.sksig != null) count++;
        return count;
    }

    /**
     * Calculate escrow address from logic sig program
     * NOTE: THIS RETURNS AN ESCROW ACCOUNT OF A LOGIC-SIG (FROM LOGIC ITSELF),
     *       IT WILL NOT RETURN THE DELEGATED ADDRESS OF THE LOGIC-SIG.
     * @return Address
     * @throws NoSuchAlgorithmException
     */
    public Address toAddress() throws NoSuchAlgorithmException {
        byte[] prefixedEncoded = this.bytesToSign();
        return new Address(Digester.digest(prefixedEncoded));
    }

    /**
     * Return prefixed program as byte array that is ready to sign
     * @return byte[]
     */
    public byte[] bytesToSign() {
        byte[] prefixedEncoded = new byte[this.logic.length + LOGIC_PREFIX.length];
        System.arraycopy(LOGIC_PREFIX, 0, prefixedEncoded, 0, LOGIC_PREFIX.length);
        System.arraycopy(this.logic, 0, prefixedEncoded, LOGIC_PREFIX.length, this.logic.length);
        return prefixedEncoded;
    }

    /**
     * Return prefixed program with multisig address as byte array that is ready to use with multisig
     * signatures on delegated logicsig programs
     * @param multisigAddress the multisig address to include in signed data
     * @return byte[]
     */
    public byte[] bytesToSignMultisig(Address multisigAddress) {
        byte[] addressBytes = multisigAddress.getBytes();
        byte[] prefixedEncoded = new byte[this.logic.length + MULTISIG_PROGRAM_PREFIX.length + addressBytes.length];
        System.arraycopy(MULTISIG_PROGRAM_PREFIX, 0, prefixedEncoded, 0, MULTISIG_PROGRAM_PREFIX.length);
        System.arraycopy(addressBytes, 0, prefixedEncoded, MULTISIG_PROGRAM_PREFIX.length, addressBytes.length);
        System.arraycopy(this.logic, 0, prefixedEncoded, MULTISIG_PROGRAM_PREFIX.length + addressBytes.length, this.logic.length);
        return prefixedEncoded;
    }

    /**
     * Return the post-quantum delegation preimage: the "PQProgram" prefix, the
     * delegating post-quantum address, and the program. Post-quantum schemes
     * sign these bytes directly.
     * @param saltedAddress the delegating post-quantum address to include in signed data
     * @return byte[]
     */
    public byte[] bytesToSignSaltedKey(Address saltedAddress) {
        byte[] addressBytes = saltedAddress.getBytes();
        byte[] prefixedEncoded = new byte[this.logic.length + PQ_PROGRAM_PREFIX.length + addressBytes.length];
        System.arraycopy(PQ_PROGRAM_PREFIX, 0, prefixedEncoded, 0, PQ_PROGRAM_PREFIX.length);
        System.arraycopy(addressBytes, 0, prefixedEncoded, PQ_PROGRAM_PREFIX.length, addressBytes.length);
        System.arraycopy(this.logic, 0, prefixedEncoded, PQ_PROGRAM_PREFIX.length + addressBytes.length, this.logic.length);
        return prefixedEncoded;
    }

    /**
     * Perform signature verification against the sender address
     * @param singleSigner only used in the case of a delegated LogicSig whose delegating account
     *                     is backed by a single private key
     * @return boolean
     */
    public boolean verify(Address singleSigner) throws NoSuchAlgorithmException {
        if (this.logic == null) {
            return false;
        }

        // At most one signature type should be present
        if (sigCount() > 1) {
            return false;
        }

        sanityCheckProgram(this.logic);

        if (this.sig != null) {
            try {
                java.security.Signature sig = java.security.Signature.getInstance(SIGN_ALGO);
                PublicKey pk;
                try {
                  pk = singleSigner.toVerifyKey();
                } catch (Exception ex) {
                  return false;
                }
                sig.initVerify(pk);
                sig.update(this.bytesToSign());
                return sig.verify(this.sig.getBytes());
            } catch (Exception ex) {
                return false;
            }
        }

        if (this.lmsig != null) {
            Address multisigAddr = this.lmsig.convertToMultisigAddress().toAddress();
            return this.lmsig.verify(this.bytesToSignMultisig(multisigAddr));
        }

        if (this.msig != null)
            return this.msig.verify(this.bytesToSign());

        if (this.sksig != null) {
            // There is no local post-quantum signature verification; consensus
            // verifies the signature bytes. Here we only confirm that the address
            // the signature authorizes -- derived from the scheme, salt and public
            // key it carries, exactly as consensus resolves it -- is the
            // delegating account.
            try {
                return SaltedAddress.fromSignature(this.sksig).equals(singleSigner);
            } catch (Exception ex) {
                return false;
            }
        }

        return true;
    }

    private static boolean nullCheck(Object o1, Object o2) {
        if (o1 == null && o2 == null) return true;
        else return o1 != null && o2 != null;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof LogicsigSignature) {
            LogicsigSignature actual = (LogicsigSignature) obj;

            if (!LogicsigSignature.nullCheck(this.logic, actual.logic)) return false;
            if (!Arrays.equals(this.logic, actual.logic)) return false;

            if (!LogicsigSignature.nullCheck(this.args, actual.args)) return false;
            if (this.args != null) {
                if (this.args.size() != actual.args.size()) return false;
                for (int i = 0; i < this.args.size(); i++) {
                    if (!Arrays.equals(this.args.get(i), actual.args.get(i))) return false;
                }
            }

            if (!LogicsigSignature.nullCheck(this.sig, actual.sig)) return false;
            if (this.sig != null && !this.sig.equals(actual.sig)) return false;

            if (!LogicsigSignature.nullCheck(this.lmsig, actual.lmsig)) return false;
            if (this.lmsig != null && !this.lmsig.equals(actual.lmsig)) return false;

            if (!LogicsigSignature.nullCheck(this.sksig, actual.sksig)) return false;
            if (this.sksig != null && !this.sksig.equals(actual.sksig)) return false;

            if (!LogicsigSignature.nullCheck(this.msig, actual.msig)) return false;
            return this.msig == null || this.msig.equals(actual.msig);
        } else {
            return false;
        }
    }
}
