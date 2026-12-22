package com.algorand.algosdk.transaction;

import java.io.Serializable;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;

import com.algorand.algosdk.crypto.*;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder(alphabetic = true)
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class HeartbeatTxnFields implements Serializable {
    // The computed default before hbChallengeDiscount was added, so that transactions, which all
    // hold a HeartbeatTxnFields, stay readable when serialized by earlier versions
    private static final long serialVersionUID = -2108861775489230540L;

    @JsonProperty("a")
    public Address hbAddress = new Address();

    @JsonProperty("prf")
    public HeartbeatProof hbProof = new HeartbeatProof();

    @JsonProperty("sd")
    public byte[] hbSeed = new byte[32];  // committee.Seed

    @JsonProperty("vid")
    public ParticipationPublicKey hbVoteID = new ParticipationPublicKey();

    @JsonProperty("kd")
    public BigInteger hbKeyDilution = BigInteger.valueOf(0);

    // If true, the heartbeat qualifies for the challenge fee discount
    @JsonProperty("c")
    public boolean hbChallengeDiscount = false;

    public HeartbeatTxnFields() {}

    public HeartbeatTxnFields(
            Address hbAddress,
            HeartbeatProof hbProof,
            byte[] hbSeed,
            ParticipationPublicKey hbVoteID,
            BigInteger hbKeyDilution
    ) {
        this(hbAddress, hbProof, hbSeed, hbVoteID, hbKeyDilution, false);
    }

    public HeartbeatTxnFields(
            Address hbAddress,
            HeartbeatProof hbProof,
            byte[] hbSeed,
            ParticipationPublicKey hbVoteID,
            BigInteger hbKeyDilution,
            boolean hbChallengeDiscount
    ) {
        this.hbAddress = Objects.requireNonNull(hbAddress, "hbAddress must not be null");
        this.hbProof = Objects.requireNonNull(hbProof, "hbProof must not be null");
        this.hbVoteID = Objects.requireNonNull(hbVoteID, "hbVoteID must not be null");
        this.hbKeyDilution = Objects.requireNonNull(hbKeyDilution, "hbKeyDilution must not be null");
        if (hbSeed == null) {
            throw new NullPointerException("hbSeed must not be null");
        }
        System.arraycopy(hbSeed, 0, this.hbSeed, 0, this.hbSeed.length);
        this.hbChallengeDiscount = hbChallengeDiscount;
    }

    // Kept for source and binary compatibility; Jackson uses the constructor below
    public HeartbeatTxnFields(
            byte[] hbAddress,
            HeartbeatProof hbProof,
            byte[] hbSeed,
            byte[] hbVoteID,
            BigInteger hbKeyDilution
    ) {
        this(hbAddress, hbProof, hbSeed, hbVoteID, hbKeyDilution, null);
    }

    @JsonCreator
    public HeartbeatTxnFields(
            @JsonProperty("a") byte[] hbAddress,
            @JsonProperty("prf") HeartbeatProof hbProof,
            @JsonProperty("sd") byte[] hbSeed,
            @JsonProperty("vid") byte[] hbVoteID,
            @JsonProperty("kd") BigInteger hbKeyDilution,
            @JsonProperty("c") Boolean hbChallengeDiscount
    ) {
        if (hbAddress != null) {
            this.hbAddress = new Address(hbAddress);
        }
        if (hbProof != null) {
            this.hbProof = hbProof;
        }
        if (hbSeed != null) {
            System.arraycopy(hbSeed, 0, this.hbSeed, 0, this.hbSeed.length);
        }
        if (hbVoteID != null) {
            this.hbVoteID = new ParticipationPublicKey(hbVoteID);
        }
        if (hbKeyDilution != null) {
            this.hbKeyDilution = hbKeyDilution;
        }
        if (hbChallengeDiscount != null) {
            this.hbChallengeDiscount = hbChallengeDiscount;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        HeartbeatTxnFields that = (HeartbeatTxnFields) o;
        return hbAddress.equals(that.hbAddress) &&
                hbProof.equals(that.hbProof) &&
                Arrays.equals(hbSeed, that.hbSeed) &&
                hbVoteID.equals(that.hbVoteID) &&
                hbKeyDilution.equals(that.hbKeyDilution) &&
                hbChallengeDiscount == that.hbChallengeDiscount;
    }
}
