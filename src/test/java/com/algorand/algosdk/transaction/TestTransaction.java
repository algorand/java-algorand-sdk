package com.algorand.algosdk.transaction;

import com.algorand.algosdk.account.Account;
import com.algorand.algosdk.builder.transaction.ApplicationBaseTransactionBuilder.HoldingReference;
import com.algorand.algosdk.crypto.*;
import com.algorand.algosdk.logic.StateSchema;
import com.algorand.algosdk.mnemonic.Mnemonic;
import com.algorand.algosdk.unit.utils.TestingUtils;
import com.algorand.algosdk.util.Encoder;
import com.algorand.algosdk.util.TestUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bouncycastle.util.encoders.Hex;
import org.junit.Assert;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class TestTransaction {
    private static Account DEFAULT_ACCOUNT = initializeDefaultAccount();

    private static Account initializeDefaultAccount() {
        try {
            String mnemonic = "awful drop leaf tennis indoor begin mandate discover uncle seven only coil atom any hospital uncover make any climb actor armed measure need above hundred";
            return new Account(mnemonic);
        } catch (Exception e) {
            fail("Failed to initialize static default account.");
        }
        return null;
    }

    private void assertEqual(Transaction actual, Transaction expected) {
        assertThat(actual).isEqualTo(expected);
        assertThat(actual.sender).isEqualTo(expected.sender);
        assertThat(actual.receiver).isEqualTo(expected.receiver);
        assertThat(actual.amount).isEqualTo(expected.amount);
        assertThat(actual.lastValid).isEqualTo(expected.lastValid);
        assertThat(actual.genesisHash).isEqualTo(expected.genesisHash);
    }

    @Test
    public void testSerialization() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        Address to = new Address("CQW2QBBUW5AGFDXMURQBRJN2AM3OHHQWXXI4PEJXRCVTEJ3E5VBTNRTEAE");
        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(from)
                .receiver(to)
                .amount(100)
                .firstValid(301)
                .lastValid(1300)
                .genesisHash(new Digest())
                .build();

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ObjectOutput out = null;
        out = new ObjectOutputStream(bos);
        out.writeObject(tx);
        out.flush();
        byte[] outBytes = bos.toByteArray();
        bos.close();
        ByteArrayInputStream bis = new ByteArrayInputStream(outBytes);
        ObjectInput in = null;
        in = new ObjectInputStream(bis);
        Transaction o = (Transaction) in.readObject();
        in.close();
        assertEqual(o, tx);
    }

    @Test
    public void testPaymentTransactionJsonSerialization() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        Address to = new Address("CQW2QBBUW5AGFDXMURQBRJN2AM3OHHQWXXI4PEJXRCVTEJ3E5VBTNRTEAE");
        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(from)
                .receiver(to)
                .amount(100)
                .firstValid(301)
                .lastValid(1300)
                .genesisHash(new Digest())
                .build();

        ObjectMapper objectMapper = new ObjectMapper();
        String transactionJson = objectMapper.writeValueAsString(tx);
        final Transaction transaction = objectMapper.readValue(transactionJson, Transaction.class);
        assertEqual(tx, transaction);
        String transactionJson1 = objectMapper.writeValueAsString(transaction);
        assertThat(transactionJson).isEqualTo(transactionJson1);
    }

    @Test
    public void testApplicationTransactionJsonSerialization() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        Transaction tx = Transaction.ApplicationUpdateTransactionBuilder()
                .sender(from)
                .applicationId(100000L)
                .firstValid(301)
                .lastValid(1300)
                .genesisHash(new Digest())
                .foreignApps(Arrays.asList(10L))
                .boxReferences(Arrays.asList(new AppBoxReference(10L, "name".getBytes())))
                .build();

        ObjectMapper objectMapper = new ObjectMapper();
        String transactionJson = objectMapper.writeValueAsString(tx);
        final Transaction transaction = objectMapper.readValue(transactionJson, Transaction.class);
        assertEqual(tx, transaction);
        String transactionJson1 = objectMapper.writeValueAsString(transaction);
        assertThat(transactionJson).isEqualTo(transactionJson1);
    }

    @Test
    public void testApplicationTransactionWithBoxes() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        Transaction tx = Transaction.ApplicationUpdateTransactionBuilder()
                .sender(from)
                .applicationId(100000L)
                .firstValid(301)
                .lastValid(1300)
                .genesisHash(new Digest())
                .foreignApps(Arrays.asList(10L, 100000L))
                .boxReferences(Arrays.asList(
                        new AppBoxReference(10L, "name".getBytes(StandardCharsets.US_ASCII)),
                        new AppBoxReference(100000L, "name2".getBytes(StandardCharsets.US_ASCII)),
                        new AppBoxReference(0L, "name3".getBytes(StandardCharsets.US_ASCII))))
                .build();

        Assert.assertEquals(3, tx.boxReferences.size());
        Assert.assertArrayEquals(
                new int[]{1, 2, 0},
                new int[]{
                        tx.boxReferences.get(0).getAppIndex(),
                        tx.boxReferences.get(1).getAppIndex(),
                        tx.boxReferences.get(2).getAppIndex(),
                });
    }

    @Test
    public void testSerializationMsgpack() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        Address to = new Address("CQW2QBBUW5AGFDXMURQBRJN2AM3OHHQWXXI4PEJXRCVTEJ3E5VBTNRTEAE");
        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(from)
                .receiver(to)
                .amount(100)
                .firstValid(301)
                .lastValid(1300)
                .genesisHash(new Digest())
                .build();

        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);

        assertEqual(o, tx);
    }

    @Test
    public void testEmptyBoxReferenceSerializationMsgpack() throws Exception {
        Transaction.BoxReference boxReference = new Transaction.BoxReference(0, new byte[]{});

        byte[] encoded = Encoder.encodeToMsgPack(boxReference);
        byte[] expectedEncoded = {(byte) 128};
        assertThat(encoded).isEqualTo(expectedEncoded);

        Transaction.BoxReference decoded = Encoder.decodeFromMsgPack(encoded, Transaction.BoxReference.class);
        assertThat(decoded).isEqualTo(boxReference);
    }

    @Test
    public void testEmptyBoxReferenceSerializationJson() throws Exception {
        Transaction.BoxReference boxReference = new Transaction.BoxReference(0, new byte[]{});

        ObjectMapper objectMapper = new ObjectMapper();
        String encoded = objectMapper.writeValueAsString(boxReference);
        String expectedEncoded = "{}";
        assertThat(encoded).isEqualTo(expectedEncoded);

        Transaction.BoxReference decoded = objectMapper.readValue(encoded, Transaction.BoxReference.class);
        assertThat(decoded).isEqualTo(boxReference);
    }

    @Test
    public void testMetadaHashBuilderMethods() throws Exception {
        // Test that the following 3 builder methods returns the same transaction
        //    metadataHash, metadataHashUTF8, and metadataHashB64
        // when given as input the same metadata hash
        // and that it is different when the input is different

        String metadataHashUTF8 = "Hello! This is the metadata hash";
        String metadataHashUTF8Different = "Hi! I am another metadata hash..";
        byte[] metadataHashBytes = metadataHashUTF8.getBytes(StandardCharsets.UTF_8);
        // The value below is the base64 of metadataHashUTF8
        String metadataHashB64 = "SGVsbG8hIFRoaXMgaXMgdGhlIG1ldGFkYXRhIGhhc2g=";

        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address manager = addr;
        Address reserve = addr;
        Address freeze = addr;
        Address clawback = addr;

        Transaction txBytes = Transaction.AssetCreateTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetTotal(100)
                .assetDecimals(5)
                .assetUnitName("tst")
                .assetName("testcoin")
                .url("https://example.com")
                .metadataHash(metadataHashBytes)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        Transaction txUTF8 = Transaction.AssetCreateTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetTotal(100)
                .assetDecimals(5)
                .assetUnitName("tst")
                .assetName("testcoin")
                .url("https://example.com")
                .metadataHashUTF8(metadataHashUTF8)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        Transaction txUTF8Different = Transaction.AssetCreateTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetTotal(100)
                .assetDecimals(5)
                .assetUnitName("tst")
                .assetName("testcoin")
                .url("https://example.com")
                .metadataHashUTF8(metadataHashUTF8Different)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        Transaction txB64 = Transaction.AssetCreateTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetTotal(100)
                .assetDecimals(5)
                .assetUnitName("tst")
                .assetName("testcoin")
                .url("https://example.com")
                .metadataHashB64(metadataHashB64)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        assertThat(txUTF8).isEqualTo(txBytes);
        assertThat(txUTF8).isEqualTo(txB64);
        assertThat(txUTF8).isNotEqualTo(txUTF8Different);
    }

    private void createAssetTest(int numDecimal, String goldenString) throws Exception {
        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address manager = addr;
        Address reserve = addr;
        Address freeze = addr;
        Address clawback = addr;
        byte[] metadataHash = Base64.getDecoder().decode("ZkFDUE80blJnTzU1ajFuZEFLM1c2U2djNEFQa2N5Rmg=");
        String url_96 = new String(new char[96]).replace("\0", "w");

        Transaction tx = Transaction.AssetCreateTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetTotal(100)
                .assetDecimals(numDecimal)
                .assetUnitName("tst")
                .assetName("testcoin")
                .url(url_96)
                .metadataHash(metadataHash)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        AssetParams expectedParams = new AssetParams(
                BigInteger.valueOf(100),
                numDecimal,
                false,
                "tst",
                "testcoin",
                url_96,
                metadataHash,
                manager,
                reserve,
                freeze,
                clawback
        );
        assertThat(expectedParams).isEqualToComparingFieldByField(tx.assetParams);

        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);

        String encodedOut = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));

        SignedTransaction decodedOut = Encoder.decodeFromMsgPack(encodedOut, SignedTransaction.class);

        assertThat(decodedOut).isEqualTo(stx);
        assertThat(encodedOut).isEqualTo(goldenString);
        assertThat(decodedOut).isEqualTo(stx);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testAssetParamsValidation() throws Exception {
        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        Address manager = addr;
        Address reserve = addr;
        Address freeze = addr;
        Address clawback = addr;
        byte[] tooShortMetadataHash = "fACPO4nRgO55j1ndAK3W6Sgc4APkcyF".getBytes(StandardCharsets.UTF_8);
        byte[] tooLongMetadataHash = "fACPO4nRgO55j1ndAK3W6Sgc4APkcyFhfACPO4nRgO55j1ndAK3W6Sgc4APkcyFh".getBytes(StandardCharsets.UTF_8);
        byte[] normalMetadataHash = Base64.getDecoder().decode("IsHwwbvsnx9X5HMW1U468AXzbvRWk8VffLw0NQrmEq0=");
        String url_100 = new String(new char[100]).replace("\0", "w");

        assertThatThrownBy(() -> new AssetParams(
                BigInteger.valueOf(100),
                3,
                false,
                "tst",
                "testcoin",
                url_100,
                normalMetadataHash,
                manager,
                reserve,
                freeze,
                clawback))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("url length must be between 0 and 96 characters (inclusive).");

        assertThatThrownBy(() -> new AssetParams(
                BigInteger.valueOf(100),
                3,
                false,
                "tst",
                "testcoin",
                "website",
                tooShortMetadataHash,
                manager,
                reserve,
                freeze,
                clawback))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("asset metadataHash must have 32 bytes");

        assertThatThrownBy(() -> new AssetParams(
                BigInteger.valueOf(100),
                3,
                false,
                "tst",
                "testcoin",
                "website",
                tooLongMetadataHash,
                manager,
                reserve,
                freeze,
                clawback))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("asset metadataHash must have 32 bytes");
    }

    @Test
    public void testMakeAssetCreateTxn() throws Exception {
        createAssetTest(0, "gqNzaWfEQF2hf4SoXzT2Wyp5p3CYbMoX2xmrRrKfxxqSa8uhSXv+qDpAIdvFVlQhkNXpz8j7m7M/9xjPBSXSUxnYuzbgvQijdHhuh6RhcGFyiaJhbcQgZkFDUE80blJnTzU1ajFuZEFLM1c2U2djNEFQa2N5RmiiYW6odGVzdGNvaW6iYXXZYHd3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d6FjxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFmxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFtxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFyxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aF0ZKJ1bqN0c3SjZmVlzRM4omZ2zgAE7A+iZ2jEIEhjtRiks8hOyBDyLU8QgcsPcfBZp6wg3sYvf3DlCToiomx2zgAE7/ejc25kxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aR0eXBlpGFjZmc=");
    }

    @Test
    public void testMakeAssetCreateTxnWithDecimals() throws Exception {
        createAssetTest(1, "gqNzaWfEQGMrl8xmewPhzZL2aLc7Wt+ZI8Ff1HXxA+xO11kbChe/tPIC5scCHv6M+cgTLl1nG9Z0406ScpoeNoIDpcLPXgujdHhuh6RhcGFyiqJhbcQgZkFDUE80blJnTzU1ajFuZEFLM1c2U2djNEFQa2N5RmiiYW6odGVzdGNvaW6iYXXZYHd3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d3d6FjxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aJkYwGhZsQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2hbcQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2hcsQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2hdGSidW6jdHN0o2ZlZc0TYKJmds4ABOwPomdoxCBIY7UYpLPITsgQ8i1PEIHLD3HwWaesIN7GL39w5Qk6IqJsds4ABO/3o3NuZMQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2kdHlwZaRhY2Zn");
    }

    @Test
    public void testSerializationAssetConfig() throws Exception {
        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address manager = addr;
        Address reserve = addr;
        Address freeze = addr;
        Address clawback = addr;

        Transaction tx = Transaction.AssetConfigureTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetIndex(1234)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(clawback)
                .build();

        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);

        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        String goldenString = "gqNzaWfEQBBkfw5n6UevuIMDo2lHyU4dS80JCCQ/vTRUcTx5m0ivX68zTKyuVRrHaTbxbRRc3YpJ4zeVEnC9Fiw3Wf4REwejdHhuiKRhcGFyhKFjxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFmxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFtxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aFyxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aRjYWlkzQTSo2ZlZc0NSKJmds4ABOwPomdoxCBIY7UYpLPITsgQ8i1PEIHLD3HwWaesIN7GL39w5Qk6IqJsds4ABO/3o3NuZMQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2kdHlwZaRhY2Zn";

        SignedTransaction o = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);

        assertThat(encodedOutBytes).isEqualTo(goldenString);
        assertThat(o).isEqualTo(stx);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testAssetConfigStrictEmptyAddressChecking() throws NoSuchAlgorithmException {
        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address manager = addr;
        Address reserve = addr;
        Address freeze = addr;

        assertThatThrownBy(() -> Transaction.AssetConfigureTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetIndex(1234)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(new Address())
                .build())
                .isInstanceOf(RuntimeException.class)
                .hasMessage("strict empty address checking requested but empty or default address supplied to one or more manager addresses");

        assertThatThrownBy(() -> Transaction.AssetConfigureTransactionBuilder()
                .sender(sender)
                .fee(10)
                .firstValid(322575)
                .lastValid(323575)
                .genesisHash(gh)
                .assetIndex(1234)
                .manager(manager)
                .reserve(reserve)
                .freeze(freeze)
                .clawback(new Address())
                .build())
                .isInstanceOf(RuntimeException.class)
                .hasMessage("strict empty address checking requested but empty or default address supplied to one or more manager addresses");
    }

    @Test
    public void testSerializationAssetFreeze() throws Exception {
        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address target = addr;
        BigInteger assetFreezeID = BigInteger.valueOf(1);
        boolean freezeState = true;
        Transaction tx = Transaction.AssetFreezeTransactionBuilder()
                .sender(sender)
                .freezeTarget(target)
                .freezeState(freezeState)
                .fee(10)
                .firstValid(322575)
                .lastValid(323576)
                .genesisHash(gh)
                .assetIndex(assetFreezeID)
                .build();
        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        SignedTransaction o = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);
        String goldenString = "gqNzaWfEQAhru5V2Xvr19s4pGnI0aslqwY4lA2skzpYtDTAN9DKSH5+qsfQQhm4oq+9VHVj7e1rQC49S28vQZmzDTVnYDQGjdHhuiaRhZnJ6w6RmYWRkxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aRmYWlkAaNmZWXNCRqiZnbOAATsD6JnaMQgSGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiKibHbOAATv+KNzbmTEIAn70nYsCPhsWua/bdenqQHeZnXXUOB+jFx2mGR9tuH9pHR5cGWkYWZyeg==";

        assertThat(encodedOutBytes).isEqualTo(goldenString);
        assertThat(o).isEqualTo(stx);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testPaymentTransaction() throws Exception {
        final String FROM_SK = "advice pudding treat near rule blouse same whisper inner electric quit surface sunny dismiss leader blood seat clown cost exist hospital century reform able sponsor";
        byte[] seed = Mnemonic.toKey(FROM_SK);
        Account account = new Account(seed);

        Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
        Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");
        Address closeTo = new Address("IDUTJEUIEVSMXTU4LGTJWZ2UE2E6TIODUKU6UW3FU3UKIQQ77RLUBBBFLA");
        String goldenString = "gqNzaWfEQPhUAZ3xkDDcc8FvOVo6UinzmKBCqs0woYSfodlmBMfQvGbeUx3Srxy3dyJDzv7rLm26BRv9FnL2/AuT7NYfiAWjdHhui6NhbXTNA+ilY2xvc2XEIEDpNJKIJWTLzpxZpptnVCaJ6aHDoqnqW2Wm6KRCH/xXo2ZlZc0EmKJmds0wsqNnZW6sZGV2bmV0LXYzMy4womdoxCAmCyAJoJOohot5WHIvpeVG7eftF+TYXEx4r7BFJpDt0qJsds00mqRub3RlxAjqABVHQ2y/lqNyY3bEIHts4k/rW6zAsWTinCIsV/X2PcOH1DkEglhBHF/hD3wCo3NuZMQg5/D4TQaBHfnzHI2HixFV9GcdUaGFwgCQhmf0SVhwaKGkdHlwZaNwYXk=";

        BigInteger firstValidRound = BigInteger.valueOf(12466);
        BigInteger lastValidRound = BigInteger.valueOf(13466);
        BigInteger amountToSend = BigInteger.valueOf(1000);
        byte[] note = Encoder.decodeFromBase64("6gAVR0Nsv5Y=");
        String genesisID = "devnet-v33.0";
        Digest genesisHash = new Digest(Encoder.decodeFromBase64("JgsgCaCTqIaLeVhyL6XlRu3n7Rfk2FxMeK+wRSaQ7dI="));

        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(fromAddr)
                .fee(4)
                .firstValid(firstValidRound)
                .lastValid(lastValidRound)
                .note(note)
                .genesisID(genesisID)
                .genesisHash(genesisHash)
                .amount(amountToSend)
                .receiver(toAddr)
                .closeRemainderTo(closeTo)
                .build();

        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);
        assertThat(o).isEqualTo(tx);

        SignedTransaction stx = account.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));

        SignedTransaction stxDecoded = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);
        assertThat(stxDecoded).isEqualTo(stx);
        assertThat(encodedOutBytes).isEqualTo(goldenString);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testTransactionGroupLimit() throws IOException, NoSuchAlgorithmException {

        Transaction[] txs = new Transaction[TxGroup.MAX_TX_GROUP_SIZE + 1];

        boolean gotExpectedException = false;
        Digest gid = null;
        try {
            gid = TxGroup.computeGroupID(txs);
        } catch (IllegalArgumentException e) {
            gotExpectedException = true;
            assertThat(e.getMessage()).isEqualTo("max group size is " + TxGroup.MAX_TX_GROUP_SIZE);
        } catch (IOException e) {
            throw e;
        }
        assertThat(gotExpectedException).isEqualTo(true);
        assertThat(gid == null);

    }

    @Test
    public void testTransactionGroup() throws Exception {
        Address from = new Address("UPYAFLHSIPMJOHVXU2MPLQ46GXJKSDCEMZ6RLCQ7GWB5PRDKJUWKKXECXI");
        Address to = new Address("UPYAFLHSIPMJOHVXU2MPLQ46GXJKSDCEMZ6RLCQ7GWB5PRDKJUWKKXECXI");
        BigInteger fee = BigInteger.valueOf(1000);
        BigInteger amount = BigInteger.valueOf(2000);
        String genesisID = "devnet-v1.0";
        Digest genesisHash = new Digest(Encoder.decodeFromBase64("sC3P7e2SdbqKJK0tbiCdK9tdSpbe6XeCGKdoNzmlj0E"));
        BigInteger firstRound1 = BigInteger.valueOf(710399);
        byte[] note1 = Encoder.decodeFromBase64("wRKw5cJ0CMo=");

        Transaction tx1 = Transaction.PaymentTransactionBuilder()
                .sender(from)
                .flatFee(fee)
                .firstValid(firstRound1)
                .lastValid(firstRound1.longValue() + 1000)
                .note(note1)
                .genesisID(genesisID)
                .genesisHash(genesisHash)
                .amount(amount)
                .receiver(to)
                .build();

        BigInteger firstRound2 = BigInteger.valueOf(710515);
        byte[] note2 = Encoder.decodeFromBase64("dBlHI6BdrIg=");

        Transaction tx2 = Transaction.PaymentTransactionBuilder()
                .sender(from)
                .flatFee(fee)
                .firstValid(firstRound2)
                .lastValid(firstRound2.longValue() + 1000)
                .note(note2)
                .genesisID(genesisID)
                .genesisHash(genesisHash)
                .amount(amount)
                .receiver(to)
                .build();

        // check serialization/deserialization without group field
        assertThat(Encoder.decodeFromMsgPack(Encoder.encodeToMsgPack(tx1), Transaction.class)).isEqualTo(tx1);
        assertThat(Encoder.decodeFromMsgPack(Encoder.encodeToMsgPack(tx2), Transaction.class)).isEqualTo(tx2);

        String goldenTx1 = "gaN0eG6Ko2FtdM0H0KNmZWXNA+iiZnbOAArW/6NnZW6rZGV2bmV0LXYxLjCiZ2jEILAtz+3tknW6iiStLW4gnSvbXUqW3ul3ghinaDc5pY9Bomx2zgAK2uekbm90ZcQIwRKw5cJ0CMqjcmN2xCCj8AKs8kPYlx63ppj1w5410qkMRGZ9FYofNYPXxGpNLKNzbmTEIKPwAqzyQ9iXHremmPXDnjXSqQxEZn0Vih81g9fEak0spHR5cGWjcGF5";
        String goldenTx2 = "gaN0eG6Ko2FtdM0H0KNmZWXNA+iiZnbOAArXc6NnZW6rZGV2bmV0LXYxLjCiZ2jEILAtz+3tknW6iiStLW4gnSvbXUqW3ul3ghinaDc5pY9Bomx2zgAK21ukbm90ZcQIdBlHI6BdrIijcmN2xCCj8AKs8kPYlx63ppj1w5410qkMRGZ9FYofNYPXxGpNLKNzbmTEIKPwAqzyQ9iXHremmPXDnjXSqQxEZn0Vih81g9fEak0spHR5cGWjcGF5";

        // goal clerk send dumps unsigned transaction as signed with empty signature in order to save tx type
        SignedTransaction stx1 = new SignedTransaction(tx1, new Signature(), new MultisigSignature(), new LogicsigSignature(), tx1.txID());
        SignedTransaction stx2 = new SignedTransaction(tx2, new Signature(), new MultisigSignature(), new LogicsigSignature(), tx2.txID());

        assertThat(Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx1))).isEqualTo(goldenTx1);
        assertThat(Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx2))).isEqualTo(goldenTx2);
        TestUtil.serializeDeserializeCheck(stx1);
        TestUtil.serializeDeserializeCheck(stx2);


        Digest gid = TxGroup.computeGroupID(tx1, tx2);
        tx1.assignGroupID(gid);
        tx2.assignGroupID(gid);

        // check serialization/deserialization with group field set
        assertThat(Encoder.decodeFromMsgPack(Encoder.encodeToMsgPack(tx1), Transaction.class)).isEqualTo(tx1);
        assertThat(Encoder.decodeFromMsgPack(Encoder.encodeToMsgPack(tx2), Transaction.class)).isEqualTo(tx2);

        // goal clerk group sets Group to every transaction and concatenate them in output file
        // simulating that behavior here
        String goldenTxg = "gaN0eG6Lo2FtdM0H0KNmZWXNA+iiZnbOAArW/6NnZW6rZGV2bmV0LXYxLjCiZ2jEILAtz+3tknW6iiStLW4gnSvbXUqW3ul3ghinaDc5pY9Bo2dycMQgLiQ9OBup9H/bZLSfQUH2S6iHUM6FQ3PLuv9FNKyt09SibHbOAAra56Rub3RlxAjBErDlwnQIyqNyY3bEIKPwAqzyQ9iXHremmPXDnjXSqQxEZn0Vih81g9fEak0so3NuZMQgo/ACrPJD2Jcet6aY9cOeNdKpDERmfRWKHzWD18RqTSykdHlwZaNwYXmBo3R4boujYW10zQfQo2ZlZc0D6KJmds4ACtdzo2dlbqtkZXZuZXQtdjEuMKJnaMQgsC3P7e2SdbqKJK0tbiCdK9tdSpbe6XeCGKdoNzmlj0GjZ3JwxCAuJD04G6n0f9tktJ9BQfZLqIdQzoVDc8u6/0U0rK3T1KJsds4ACttbpG5vdGXECHQZRyOgXayIo3JjdsQgo/ACrPJD2Jcet6aY9cOeNdKpDERmfRWKHzWD18RqTSyjc25kxCCj8AKs8kPYlx63ppj1w5410qkMRGZ9FYofNYPXxGpNLKR0eXBlo3BheQ==";
        stx1 = new SignedTransaction(tx1, new Signature(), new MultisigSignature(), new LogicsigSignature(), tx1.txID());
        stx2 = new SignedTransaction(tx2, new Signature(), new MultisigSignature(), new LogicsigSignature(), tx2.txID());
        byte[] stx1Enc = Encoder.encodeToMsgPack(stx1);
        byte[] stx2Enc = Encoder.encodeToMsgPack(stx2);
        byte[] concat = Arrays.copyOf(stx1Enc, stx1Enc.length + stx2Enc.length);
        System.arraycopy(stx2Enc, 0, concat, stx1Enc.length, stx2Enc.length);

        assertThat(Encoder.encodeToBase64(concat)).isEqualTo(goldenTxg);

        // check assignGroupID
        Transaction[] result = TxGroup.assignGroupID(tx1, tx2);
        assertThat(result).hasSize(2);

        result = TxGroup.assignGroupID(from, tx1, tx2);
        assertThat(result).hasSize(2);


        result = TxGroup.assignGroupID(to, tx1, tx2);
        assertThat(result).hasSize(0);
    }

    @Test
    public void testTransactionGroupEmpty() throws IOException {
        assertThatThrownBy(() -> TxGroup.computeGroupID())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("empty transaction list");
    }

    @Test
    public void testTransactionGroupNull() throws IOException {
        assertThatThrownBy(() -> TxGroup.computeGroupID())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("empty transaction list");
    }

    @Test
    public void testMakeAssetAcceptanceTxn() throws Exception {

        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address recipient = addr;

        BigInteger assetIndex = BigInteger.valueOf(1);
        BigInteger firstValidRound = BigInteger.valueOf(322575);
        BigInteger lastValidRound = BigInteger.valueOf(323575);

        Transaction tx = Transaction.AssetAcceptTransactionBuilder()
                .acceptingAccount(recipient)
                .fee(10)
                .firstValid(firstValidRound)
                .lastValid(lastValidRound)
                .genesisHash(gh)
                .assetIndex(assetIndex)
                .build();
        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);
        assertThat(o).isEqualTo(tx);

        /*  Example from: go-algorand-sdk/transaction/transaction_test.go
        {
            "sig:b64": "nuras5PxJv/AHQXzuV37XMymvFWViptRt76jPRYzrcVy0iL4r15gVKpPbpcFnhGvf5VMmkET4ksqzydy2X2GCA==",
            "txn": {
              "arcv:b64": "CfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f0=",
              "fee": 2280,
              "fv": 322575,
              "gh:b64": "SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=",
              "lv": 323575,
              "snd:b64": "CfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f0=",
              "type": "axfer",
              "xaid": 1
            }
          }
         */
        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        String goldenString = "gqNzaWfEQJ7q2rOT8Sb/wB0F87ld+1zMprxVlYqbUbe+oz0WM63FctIi+K9eYFSqT26XBZ4Rr3+VTJpBE+JLKs8nctl9hgijdHhuiKRhcmN2xCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aNmZWXNCOiiZnbOAATsD6JnaMQgSGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiKibHbOAATv96NzbmTEIAn70nYsCPhsWua/bdenqQHeZnXXUOB+jFx2mGR9tuH9pHR5cGWlYXhmZXKkeGFpZAE=";

        SignedTransaction stxDecoded = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);
        assertThat(stxDecoded).isEqualTo(stx);
        assertThat(encodedOutBytes).isEqualTo(goldenString);
        TestUtil.serializeDeserializeCheck(stx);
    }


    @Test
    public void testMakeAssetTransferTxn() throws Exception {

        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address sender = addr;
        Address recipient = addr;
        Address closeAssetsTo = addr;

        BigInteger assetIndex = BigInteger.valueOf(1);
        BigInteger firstValidRound = BigInteger.valueOf(322575);
        BigInteger lastValidRound = BigInteger.valueOf(323576);
        BigInteger amountToSend = BigInteger.valueOf(1);

        Transaction tx = Transaction.AssetTransferTransactionBuilder()
                .sender(sender)
                .assetReceiver(recipient)
                .assetCloseTo(closeAssetsTo)
                .assetAmount(amountToSend)
                .flatFee(10)
                .firstValid(firstValidRound)
                .lastValid(lastValidRound)
                .genesisHash(gh)
                .assetIndex(assetIndex)
                .build();


        Account.setFeeByFeePerByte(tx, BigInteger.valueOf(10));
        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);
        assertThat(o).isEqualTo(tx);

        /*
         * Golden from: go-algorand-sdk/transaction/transaction_test.go
            {
              "sig:b64": "2QSzdZ18WrohAol0XWfT+FtX3Bouy+iPL2kzVPh+/B8w12MZAPL4t56y5BR9BVOd4kPhV8w/vMrHg5SUi1uvBA==",
              "txn": {
                "aamt": 1,
                "aclose:b64": "CfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f0=",
                "arcv:b64": "CfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f0=",
                "fee": 2750,
                "fv": 322575,
                "gh:b64": "SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=",
                "lv": 323576,
                "snd:b64": "CfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f0=",
                "type": "axfer",
                "xaid": 1
              }
            }
         */
        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        String goldenString = "gqNzaWfEQNkEs3WdfFq6IQKJdF1n0/hbV9waLsvojy9pM1T4fvwfMNdjGQDy+LeesuQUfQVTneJD4VfMP7zKx4OUlItbrwSjdHhuiqRhYW10AaZhY2xvc2XEIAn70nYsCPhsWua/bdenqQHeZnXXUOB+jFx2mGR9tuH9pGFyY3bEIAn70nYsCPhsWua/bdenqQHeZnXXUOB+jFx2mGR9tuH9o2ZlZc0KvqJmds4ABOwPomdoxCBIY7UYpLPITsgQ8i1PEIHLD3HwWaesIN7GL39w5Qk6IqJsds4ABO/4o3NuZMQgCfvSdiwI+Gxa5r9t16epAd5mdddQ4H6MXHaYZH224f2kdHlwZaVheGZlcqR4YWlkAQ==";

        SignedTransaction stxDecoded = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);

        assertThat(stxDecoded).isEqualTo(stx);
        assertThat(encodedOutBytes).isEqualTo(goldenString);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testMakeAssetRevocationTransaction() throws Exception {

        Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
        Address revoker = addr;
        Address revokeFrom = addr;
        Address receiver = addr;

        BigInteger assetIndex = BigInteger.valueOf(1);
        BigInteger firstValidRound = BigInteger.valueOf(322575);
        BigInteger lastValidRound = BigInteger.valueOf(323575);
        BigInteger amountToSend = BigInteger.valueOf(1);

        Transaction tx = Transaction.AssetClawbackTransactionBuilder()
                .sender(revoker)
                .assetClawbackFrom(revokeFrom)
                .assetReceiver(receiver)
                .assetAmount(amountToSend)
                .flatFee(10)
                .firstValid(firstValidRound)
                .lastValid(lastValidRound)
                .genesisHash(gh)
                .assetIndex(assetIndex)
                .build();


        Account.setFeeByFeePerByte(tx, BigInteger.valueOf(10));
        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);
        assertThat(o).isEqualTo(tx);

        SignedTransaction stx = DEFAULT_ACCOUNT.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        String goldenString = "gqNzaWfEQHsgfEAmEHUxLLLR9s+Y/yq5WeoGo/jAArCbany+7ZYwExMySzAhmV7M7S8+LBtJalB4EhzEUMKmt3kNKk6+vAWjdHhuiqRhYW10AaRhcmN2xCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aRhc25kxCAJ+9J2LAj4bFrmv23Xp6kB3mZ111Dgfoxcdphkfbbh/aNmZWXNCqqiZnbOAATsD6JnaMQgSGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiKibHbOAATv96NzbmTEIAn70nYsCPhsWua/bdenqQHeZnXXUOB+jFx2mGR9tuH9pHR5cGWlYXhmZXKkeGFpZAE=";
        SignedTransaction stxDecoded = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);

        assertThat(stxDecoded).isEqualTo(stx);
        assertThat(encodedOutBytes).isEqualTo(goldenString);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void testEncoding() throws Exception {
        Address addr1 = new Address("726KBOYUJJNE5J5UHCSGQGWIBZWKCBN4WYD7YVSTEXEVNFPWUIJ7TAEOPM");
        Address addr2 = new Address("42NJMHTPFVPXVSDGA6JGKUV6TARV5UZTMPFIREMLXHETRKIVW34QFSDFRE");
        Account account1 = new Account(Encoder.decodeFromBase64("cv8E0Ln24FSkwDgGeuXKStOTGcze5u8yldpXxgrBxumFPYdMJymqcGoxdDeyuM8t6Kxixfq0PJCyJP71uhYT7w=="));

        String lease = "f4OxZX/x/FO5LcGBSKHWXfwtSx+j1ncoSt3SABJtkGk=";
        Transaction txn = Transaction.PaymentTransactionBuilder()
                .sender(account1.getAddress())
                .fee(Account.MIN_TX_FEE_UALGOS.longValue() * 10)
                .firstValid(12345)
                .lastValid(12346)
                .genesisHashB64("f4OxZX/x/FO5LcGBSKHWXfwtSx+j1ncoSt3SABJtkGk=")
                .amount(5000)
                .receiver(addr1)
                .closeRemainderTo(addr2)
                .leaseB64(lease)
                .build();

        byte[] packed = Encoder.encodeToMsgPack(txn);
        Transaction txnDecoded = Encoder.decodeFromMsgPack(packed, Transaction.class);
        assertThat(txnDecoded.lease).isEqualTo(txn.lease);
        assertThat(txnDecoded.lease).isEqualTo(Encoder.decodeFromBase64(lease));
        assertThat(txnDecoded).isEqualTo(txn);
    }

    @Test
    public void testTransactionWithLease() throws Exception {

        final String FROM_SK = "advice pudding treat near rule blouse same whisper inner electric quit surface sunny dismiss leader blood seat clown cost exist hospital century reform able sponsor";
        byte[] seed = Mnemonic.toKey(FROM_SK);
        Account account = new Account(seed);

        Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
        Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");
        Address closeTo = new Address("IDUTJEUIEVSMXTU4LGTJWZ2UE2E6TIODUKU6UW3FU3UKIQQ77RLUBBBFLA");
        String goldenString = "gqNzaWfEQOMmFSIKsZvpW0txwzhmbgQjxv6IyN7BbV5sZ2aNgFbVcrWUnqPpQQxfPhV/wdu9jzEPUU1jAujYtcNCxJ7ONgejdHhujKNhbXTNA+ilY2xvc2XEIEDpNJKIJWTLzpxZpptnVCaJ6aHDoqnqW2Wm6KRCH/xXo2ZlZc0FLKJmds0wsqNnZW6sZGV2bmV0LXYzMy4womdoxCAmCyAJoJOohot5WHIvpeVG7eftF+TYXEx4r7BFJpDt0qJsds00mqJseMQgAQIDBAECAwQBAgMEAQIDBAECAwQBAgMEAQIDBAECAwSkbm90ZcQI6gAVR0Nsv5ajcmN2xCB7bOJP61uswLFk4pwiLFf19j3Dh9Q5BIJYQRxf4Q98AqNzbmTEIOfw+E0GgR358xyNh4sRVfRnHVGhhcIAkIZn9ElYcGihpHR5cGWjcGF5";

        BigInteger firstValidRound = BigInteger.valueOf(12466);
        BigInteger lastValidRound = BigInteger.valueOf(13466);
        BigInteger amountToSend = BigInteger.valueOf(1000);
        byte[] note = Encoder.decodeFromBase64("6gAVR0Nsv5Y=");
        String genesisID = "devnet-v33.0";
        Digest genesisHash = new Digest(Encoder.decodeFromBase64("JgsgCaCTqIaLeVhyL6XlRu3n7Rfk2FxMeK+wRSaQ7dI="));
        byte[] lease = {1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4};

        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(fromAddr)
                .fee(4)
                .firstValid(firstValidRound)
                .lastValid(lastValidRound)
                .note(note)
                .genesisID(genesisID)
                .genesisHash(genesisHash)
                .amount(amountToSend)
                .receiver(toAddr)
                .closeRemainderTo(closeTo)
                .lease(lease)
                .build();
        byte[] outBytes = Encoder.encodeToMsgPack(tx);
        Transaction o = Encoder.decodeFromMsgPack(outBytes, Transaction.class);
        assertThat(o).isEqualTo(tx);

        SignedTransaction stx = account.signTransaction(tx);
        String encodedOutBytes = Encoder.encodeToBase64(Encoder.encodeToMsgPack(stx));
        SignedTransaction stxDecoded = Encoder.decodeFromMsgPack(encodedOutBytes, SignedTransaction.class);

        assertThat(stxDecoded).isEqualTo(stx);
        assertThat(encodedOutBytes).isEqualTo(goldenString);
        TestUtil.serializeDeserializeCheck(stx);
    }

    @Test
    public void EmptyByteArraysShouldBeRejected() throws Exception {
        Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
        Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");

        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(fromAddr)
                .fee(4)
                .firstValid(1)
                .lastValid(10)
                .amount(1)
                .genesisHash(new Digest())
                .receiver(toAddr)
                .note(new byte[]{})
                .lease(new byte[]{})
                .build();

        assertThat(tx.note).isNull();
        assertThat(tx.lease).isNull();
    }

    @Test
    public void testDeserializationHeartbeats() throws Exception {

        Address hbAddress = new Address("NRJ2UKUNLR3FHLTIYG5RP576RXX7MAU25F7DW6LCM5D45WF67H6EFQMWNM");
        Address snd = new Address("GAU5WA6DT2EPFS6LKOA333BQP67NXIHZ7JPOOHMZWJDPZRL4XMHDDDUCKA");
        String goldenString = "gqRsc2lngaFsxAYLMSAyAxKjdHhuhqJmdmqiZ2jEIP9SQzAGyec/v8omzEOW3/GIM+a7bvPaU5D/ohX7qjFtomhihaFhxCBsU6oqjVx2U65owbsX9/6N7/YCmul+O3liZ0fO2L75/KJrZGSjcHJmhaFwxCAM1TyIrIbgm+yPLT9so6VDI3rKl33t4c4RSGJv6G12eaNwMXPEQBETln14zJzQ1Mb/SNjmDNl0fyQ4DPBQZML8iTEbhqBj+YDAgpNSEduWj7OuVkCSQMq4N/Er/+2HfKUHu//spgOicDLEIB9c5n7WgG+5aOdjfBmuxH3z4TYiQzDVYKjBLhv4IkNfo3Ayc8RAeKpQ+o/GJyGCH0I4f9luN0i7BPXlMlaJAuXLX5Ng8DTN0vtZtztjqYfkwp1cVOYPu+Fce3aIdJHVoUDaJaMIDqFzxEBQN41y5zAZhYHQWf2wWF6CGboqQk6MxDcQ76zXHvVtzrAPUWXZDt4IB8Ha1z+54Hc6LmEoG090pk0IYs+jLN8HonNkxCCPVPjiD5O7V0c3P/SVsHmED7slwllta7c92WiKwnvgoqN2aWTEIHBy8sOi/V0YKXJw8VtW40MbqhtUyO9HC9m/haf84xiGomx2dKNzbmTEIDAp2wPDnojyy8tTgb3sMH++26D5+l7nHZmyRvzFfLsOpHR5cGWiaGI=";

        SignedTransaction o = Encoder.decodeFromMsgPack(goldenString, SignedTransaction.class);
        assertThat(o.tx.type).isEqualTo(Transaction.Type.Heartbeat);
        assertThat(o.tx.heartbeatFields.hbKeyDilution).isEqualTo(100);
        assertThat(o.tx.heartbeatFields.hbAddress).isEqualTo(hbAddress);
        // a heartbeat without the challenge discount decodes to false
        assertThat(o.tx.heartbeatFields.hbChallengeDiscount).isFalse();
        TestUtil.serializeDeserializeCheck(o);
    }

    @Test
    public void testEqualsCoversAppCallAndAccessFields() throws Exception {
        Address sender = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");

        // Build twice with separately-allocated argument arrays: equality must be
        // by content, not reference
        java.util.function.Supplier<Transaction> build = () -> {
            try {
                return Transaction.ApplicationCallTransactionBuilder()
                        .sender(sender)
                        .applicationId(1001L)
                        .args(Collections.singletonList("arg".getBytes()))
                        .accounts(Collections.singletonList(sender))
                        .foreignApps(Collections.singletonList(55L))
                        .firstValid(1000)
                        .lastValid(2000)
                        .genesisHash(new Digest(gh))
                        .build();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };

        Transaction a = build.get();
        Transaction b = build.get();
        assertThat(a).isEqualTo(b);

        // Decode-vs-built equality now covers the app-call fields
        Transaction decoded = Encoder.decodeFromMsgPack(
                Encoder.encodeToBase64(Encoder.encodeToMsgPack(a)), Transaction.class);
        assertThat(decoded).isEqualTo(a);

        // Each app-call, access and state proof field participates in equality on its own
        Map<String, Consumer<Transaction>> changes = new LinkedHashMap<>();
        changes.put("applicationArgs", t -> t.applicationArgs = Collections.singletonList("other".getBytes()));
        changes.put("onCompletion", t -> t.onCompletion = Transaction.OnCompletion.OptInOC);
        changes.put("approvalProgram", t -> t.approvalProgram = new TEALProgram(new byte[]{0x06}));
        changes.put("clearStateProgram", t -> t.clearStateProgram = new TEALProgram(new byte[]{0x06}));
        changes.put("accounts", t -> t.accounts = Arrays.asList(sender, sender));
        changes.put("foreignApps", t -> t.foreignApps = Collections.singletonList(56L));
        changes.put("foreignAssets", t -> t.foreignAssets = Collections.singletonList(57L));
        changes.put("boxReferences", t -> t.boxReferences =
                Collections.singletonList(new Transaction.BoxReference(0, "box".getBytes())));
        changes.put("globalStateSchema", t -> t.globalStateSchema = new StateSchema(1, 0));
        changes.put("localStateSchema", t -> t.localStateSchema = new StateSchema(0, 1));
        changes.put("applicationId", t -> t.applicationId = 2002L);
        changes.put("extraPages", t -> t.extraPages = 1L);
        changes.put("rejectVersion", t -> t.rejectVersion = 1L);
        changes.put("access", t -> t.access = Collections.singletonList(ResourceRef.forAsset(9L)));
        changes.put("stateProofType", t -> t.stateProofType = 1);
        changes.put("stateProof", t -> t.stateProof = Collections.singletonMap("w", 1));
        changes.put("stateProofMessage", t -> t.stateProofMessage = Collections.singletonMap("f", 1));

        for (Map.Entry<String, Consumer<Transaction>> change : changes.entrySet()) {
            Transaction changed = build.get();
            change.getValue().accept(changed);
            assertThat(changed).as(change.getKey()).isNotEqualTo(a);
            assertThat(a).as(change.getKey()).isNotEqualTo(changed);

            Transaction changedAgain = build.get();
            change.getValue().accept(changedAgain);
            assertThat(changedAgain).as(change.getKey()).isEqualTo(changed);
        }
    }

    // Encode a state proof transaction with byte arrays nested in maps and lists
    private static byte[] encodeStateProofTxn(int pathByte, int messageByte) throws Exception {
        Map<String, Object> sigProofs = new LinkedHashMap<>();
        sigProofs.put("pth", Arrays.asList(new byte[]{1, 2, 3}, new byte[]{4, 5, (byte) pathByte}));
        sigProofs.put("td", 1);

        Transaction tx = new Transaction();
        tx.type = Transaction.Type.StateProof;
        tx.stateProofType = 0;
        tx.stateProof = new LinkedHashMap<>();
        tx.stateProof.put("S", sigProofs);
        tx.stateProof.put("c", new byte[]{7, 8, 9});
        tx.stateProof.put("w", 5000000000L);
        tx.stateProofMessage = new LinkedHashMap<>();
        tx.stateProofMessage.put("b", new byte[]{10, 11, (byte) messageByte});
        tx.stateProofMessage.put("f", 257);
        return Encoder.encodeToMsgPack(tx);
    }

    @Test
    public void testStateProofEqualityComparesNestedContents() throws Exception {
        byte[] encoded = encodeStateProofTxn(6, 12);
        Transaction first = Encoder.decodeFromMsgPack(encoded, Transaction.class);
        Transaction second = Encoder.decodeFromMsgPack(encoded, Transaction.class);
        assertThat(first.stateProof).containsKeys("S", "c", "w");
        assertThat(first.stateProofMessage).containsKeys("b", "f");
        assertThat(first).isEqualTo(second);

        // a single differing nested byte in either field is a difference
        assertThat(Encoder.decodeFromMsgPack(encodeStateProofTxn(99, 12), Transaction.class)).isNotEqualTo(first);
        assertThat(Encoder.decodeFromMsgPack(encodeStateProofTxn(6, 99), Transaction.class)).isNotEqualTo(first);

        // so is a missing key
        second.stateProof.remove("w");
        assertThat(second).isNotEqualTo(first);
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    public void testZeroFeeSurvivesDecoding() throws Exception {
        Transaction tx = Transaction.PaymentTransactionBuilder()
                .sender(DEFAULT_ACCOUNT.getAddress())
                .receiver(DEFAULT_ACCOUNT.getAddress())
                .amount(1)
                .flatFee(0)
                .firstValid(1)
                .lastValid(10)
                .genesisHash(new byte[32])
                .build();
        byte[] encoded = Encoder.encodeToMsgPack(tx);

        Transaction decoded = Encoder.decodeFromMsgPack(encoded, Transaction.class);
        assertThat(decoded.fee).isEqualTo(BigInteger.ZERO);
        assertThat(Encoder.encodeToMsgPack(decoded)).isEqualTo(encoded);
    }

    @Test
    public void testHeartbeatChallengeDiscountRoundTrip() throws Exception {
        // The plain golden is the "hb" map from testDeserializationHeartbeats. The discounted golden is that heartbeat
        // with HbChallengeDiscount = true, as encoded by go-algorand-sdk's msgpack.Encode(types.HeartbeatTxnFields)
        String addressEntry = "a161c4206c53aa2a8d5c7653ae68c1bb17f7fe8deff6029ae97e3b79626747ced8bef9fc";
        String remainingEntries = "a26b6464a370726685a170c4200cd53c88ac86e09bec8f2d3f6ca3a543237aca977dede1ce1148626fe86d7679a3703173c4401113967d78cc9cd0d4c6ff48d8e60cd9747f24380cf05064c2fc89311b86a063f980c082935211db968fb3ae56409240cab837f12bffed877ca507bbffeca603a27032c4201f5ce67ed6806fb968e7637c19aec47df3e136224330d560a8c12e1bf822435fa3703273c44078aa50fa8fc62721821f42387fd96e3748bb04f5e532568902e5cb5f9360f034cdd2fb59b73b63a987e4c29d5c54e60fbbe15c7b76887491d5a140da25a3080ea173c44050378d72e730198581d059fdb0585e8219ba2a424e8cc43710efacd71ef56dceb00f5165d90ede0807c1dad73fb9e0773a2e61281b4f74a64d0862cfa32cdf07a27364c4208f54f8e20f93bb5747373ff495b079840fbb25c2596d6bb73dd9688ac27be0a2a3766964c4207072f2c3a2fd5d18297270f15b56e3431baa1b54c8ef470bd9bf85a7fce31886";
        // the discount is key "c" (a1 63) with value true (c3), sorted between "a" and "kd" (a2 6b 64)
        String goldenPlain = "85" + addressEntry + remainingEntries;
        String goldenDiscounted = "86" + addressEntry + "a163c3" + remainingEntries;

        HeartbeatTxnFields plain = Encoder.decodeFromMsgPack(
                Hex.decode(goldenPlain), HeartbeatTxnFields.class);
        assertThat(plain.hbChallengeDiscount).isFalse();
        assertThat(Hex.toHexString(Encoder.encodeToMsgPack(plain))).isEqualTo(goldenPlain);

        // set through the constructor, the flag encodes to the golden bytes
        HeartbeatTxnFields discounted = new HeartbeatTxnFields(
                plain.hbAddress, plain.hbProof, plain.hbSeed, plain.hbVoteID, plain.hbKeyDilution, true);
        assertThat(Hex.toHexString(Encoder.encodeToMsgPack(discounted))).isEqualTo(goldenDiscounted);

        HeartbeatTxnFields decoded = Encoder.decodeFromMsgPack(
                Hex.decode(goldenDiscounted), HeartbeatTxnFields.class);
        assertThat(decoded.hbChallengeDiscount).isTrue();
        assertThat(decoded).isEqualTo(discounted);
        assertThat(decoded).isNotEqualTo(plain);
    }

    @Test
    public void testHeartbeatFiveArgumentByteConstructor() throws Exception {
        byte[] address = new byte[32];
        byte[] seed = new byte[32];
        byte[] voteID = new byte[32];
        address[0] = 1;
        seed[0] = 2;
        voteID[0] = 3;

        HeartbeatTxnFields fields = new HeartbeatTxnFields(
                address, new HeartbeatProof(), seed, voteID, BigInteger.valueOf(100));
        HeartbeatTxnFields withNullDiscount = new HeartbeatTxnFields(
                address, new HeartbeatProof(), seed, voteID, BigInteger.valueOf(100), null);
        byte[] encoded = Encoder.encodeToMsgPack(fields);
        assertThat(fields.hbChallengeDiscount).isFalse();
        assertThat(encoded).isEqualTo(Encoder.encodeToMsgPack(withNullDiscount));
        assertThat(Encoder.decodeFromMsgPack(encoded, HeartbeatTxnFields.class)).isEqualTo(fields);
    }

    @Nested
    class TestFees {
        @Test
        public void TxnCannotHaveBothFeeAndFlatFee() throws Exception {
            Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
            Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");

            Exception exception = assertThrows(IllegalArgumentException.class, () -> {
                Transaction.PaymentTransactionBuilder()
                        .sender(fromAddr)
                        .fee(4)
                        .flatFee(4)
                        .firstValid(1)
                        .lastValid(10)
                        .amount(1)
                        .genesisHash(new Digest())
                        .receiver(toAddr)
                        .note(new byte[]{})
                        .lease(new byte[]{})
                        .build();
            });

            String expected = "Cannot set both fee and flatFee.";
            String actual = exception.getMessage();

            assertThat(actual.contains(expected));
        }

        @Test
        public void TxnUsingFlatFee() throws Exception {
            Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
            Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");

            Transaction tx = Transaction.PaymentTransactionBuilder()
                    .sender(fromAddr)
                    .flatFee(1)
                    .firstValid(1)
                    .lastValid(10)
                    .amount(1)
                    .genesisHash(new Digest())
                    .receiver(toAddr)
                    .note(new byte[]{})
                    .lease(new byte[]{})
                    .build();

            assertThat(tx.fee).isEqualTo(1);
        }

        @Test
        public void TxnZeroFlatFeeNotOverriddenWithMinFee() throws Exception {
            Address fromAddr = new Address("47YPQTIGQEO7T4Y4RWDYWEKV6RTR2UNBQXBABEEGM72ESWDQNCQ52OPASU");
            Address toAddr = new Address("PNWOET7LLOWMBMLE4KOCELCX6X3D3Q4H2Q4QJASYIEOF7YIPPQBG3YQ5YI");

            Transaction tx = Transaction.PaymentTransactionBuilder()
                    .sender(fromAddr)
                    .flatFee(0)
                    .firstValid(1)
                    .lastValid(10)
                    .amount(1)
                    .genesisHash(new Digest())
                    .receiver(toAddr)
                    .note(new byte[]{})
                    .lease(new byte[]{})
                    .build();

            assertThat(tx.fee).isEqualTo(0);
        }

        @Test
        public void TxnEstimatedFeeOverridenWithMinFee() throws Exception {
            Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
            byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
            Address sender = addr;
            Address recipient = addr;
            Address closeAssetsTo = addr;

            BigInteger assetIndex = BigInteger.valueOf(1);
            BigInteger firstValidRound = BigInteger.valueOf(322575);
            BigInteger lastValidRound = BigInteger.valueOf(323576);
            BigInteger amountToSend = BigInteger.valueOf(1);

            Transaction tx = Transaction.AssetTransferTransactionBuilder()
                    .sender(sender)
                    .assetReceiver(recipient)
                    .assetCloseTo(closeAssetsTo)
                    .assetAmount(amountToSend)
                    .fee(0)
                    .firstValid(firstValidRound)
                    .lastValid(lastValidRound)
                    .genesisHash(gh)
                    .assetIndex(assetIndex)
                    .build();
            assertThat(tx.fee).isEqualTo(1000);
        }

        @Test
        public void TxnEstimatedDefaultFee() throws Exception {
            Address addr = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
            byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");
            Address sender = addr;
            Address recipient = addr;
            Address closeAssetsTo = addr;

            BigInteger assetIndex = BigInteger.valueOf(1);
            BigInteger firstValidRound = BigInteger.valueOf(322575);
            BigInteger lastValidRound = BigInteger.valueOf(323576);
            BigInteger amountToSend = BigInteger.valueOf(1);

            Transaction tx = Transaction.AssetTransferTransactionBuilder()
                    .sender(sender)
                    .assetReceiver(recipient)
                    .assetCloseTo(closeAssetsTo)
                    .assetAmount(amountToSend)
                    .firstValid(firstValidRound)
                    .lastValid(lastValidRound)
                    .genesisHash(gh)
                    .assetIndex(assetIndex)
                    .build();
            assertThat(tx.fee).isEqualTo(1000);
        }
    }

    @Test
    public void testApplicationCallRejectVersion() throws Exception {
        Address from = new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");

        // Test with specific rejectVersion
        Transaction txWithReject = Transaction.ApplicationCallTransactionBuilder()
                .sender(from)
                .applicationId(123L)
                .firstValid(1000)
                .lastValid(2000)
                .genesisHash(gh)
                .rejectVersion(5L)
                .build();

        // Verify rejectVersion is set
        assertThat(txWithReject.rejectVersion).isEqualTo(5L);

        // Test serialization/deserialization with msgpack
        byte[] encodedTxn = Encoder.encodeToMsgPack(txWithReject);
        Transaction decodedTxn = Encoder.decodeFromMsgPack(encodedTxn, Transaction.class);
        assertThat(decodedTxn.rejectVersion).isEqualTo(5L);
        assertEqual(txWithReject, decodedTxn);

        // Test serialization/deserialization with JSON
        ObjectMapper objectMapper = new ObjectMapper();
        String transactionJson = objectMapper.writeValueAsString(txWithReject);
        Transaction jsonDecodedTxn = objectMapper.readValue(transactionJson, Transaction.class);
        assertThat(jsonDecodedTxn.rejectVersion).isEqualTo(5L);
        assertEqual(txWithReject, jsonDecodedTxn);

        // Verify aprv field is present in JSON when rejectVersion is non-zero
        assertThat(transactionJson).contains("\"aprv\":5");

        // Test with default rejectVersion (should be 0)
        Transaction txDefault = Transaction.ApplicationCallTransactionBuilder()
                .sender(from)
                .applicationId(456L)
                .firstValid(1000)
                .lastValid(2000)
                .genesisHash(gh)
                .build();

        // Verify default rejectVersion is 0
        assertThat(txDefault.rejectVersion).isEqualTo(0L);

        // Verify aprv field is NOT present in JSON when rejectVersion is 0 (default omission)
        String txDefaultJson = objectMapper.writeValueAsString(txDefault);
        assertThat(txDefaultJson).doesNotContain("aprv");

        // Test explicit 0 rejectVersion
        Transaction txExplicitZero = Transaction.ApplicationCallTransactionBuilder()
                .sender(from)
                .applicationId(456L)
                .firstValid(1000)
                .lastValid(2000)
                .genesisHash(gh)
                .rejectVersion(0L)
                .build();

        assertThat(txExplicitZero.rejectVersion).isEqualTo(0L);
        assertEqual(txDefault, txExplicitZero);

        // Verify aprv field is NOT present in JSON when rejectVersion is explicitly 0
        String txExplicitZeroJson = objectMapper.writeValueAsString(txExplicitZero);
        assertThat(txExplicitZeroJson).doesNotContain("aprv");
    }

    @Test
    public void testApplicationCallAccessOrdering() throws Exception {
        Address from = new Address("BH55E5RMBD4GYWXGX5W5PJ5JAHPGM5OXKDQH5DC4O2MGI7NW4H6VOE4CP4");
        byte[] gh = Encoder.decodeFromBase64("SGO1GKSzyE7IEPItTxCByw9x8FmnrCDexi9/cOUJOiI=");

        Address addr1 = new Address("FDMKB5D72THLYSJEBHBDHUE7XFRDOM5IHO44SOJ7AWPD6EZMWOQ2WKN7HQ");
        HoldingReference holding = new HoldingReference(addr1, 123L);

        Transaction tx = Transaction.ApplicationCallTransactionBuilder()
                .sender(from)
                .applicationId(111L)
                .firstValid(322575)
                .lastValid(322575)
                .genesisHash(gh)
                .holdings(Arrays.asList(holding))
                .useAccess(true)
                .build();

        // Verify access field ordering
        assertThat(tx.access.size()).isEqualTo(3);
        assertThat(tx.access.get(2).holding.addressIndex).isEqualTo(1);  // index=1

        // Make a deep copy
        String encoded = Encoder.encodeToBase64(Encoder.encodeToMsgPack(tx));
        Transaction tx2 = Encoder.decodeFromMsgPack(encoded, tx.getClass());
        assertEqual(tx, tx2);

        // Reorder holdings
        ArrayList<ResourceRef> reorderedAccess = new ArrayList<>();
        reorderedAccess.add(tx.access.get(2)); // index=1
        reorderedAccess.add(tx.access.get(0)); // index=0
        reorderedAccess.add(tx.access.get(1)); // index=2
        tx.access = reorderedAccess;

        TestUtil.serializeDeserializeCheck(tx);

        encoded = Encoder.encodeToBase64(Encoder.encodeToMsgPack(tx));
        Transaction decoded = Encoder.decodeFromMsgPack(encoded, tx.getClass());
        // The reordered access list round-trips faithfully, and is a genuinely
        // different transaction than the original ordering (indices shift meaning)
        assertEqual(tx, decoded);
        assertThat(decoded).isNotEqualTo(tx2);
    }

    // The payment below, written with ObjectOutputStream by the SDK before hbChallengeDiscount was added
    private static final String JAVA_SERIALIZED_PAYMENT =
            "rO0ABXNyACxjb20uYWxnb3JhbmQuYWxnb3Nkay50cmFuc2FjdGlvbi5UcmFuc2FjdGlvbmMGle6fYRTOAgAxWgALZnJlZXplU3RhdGVaAAdu" +
            "b25wYXJ0TAAGYWNjZXNzdAAQTGphdmEvdXRpbC9MaXN0O0wACGFjY291bnRzcQB+AAFMAAZhbW91bnR0ABZMamF2YS9tYXRoL0JpZ0ludGVn" +
            "ZXI7TAAPYXBwbGljYXRpb25BcmdzcQB+AAFMAA1hcHBsaWNhdGlvbklkdAAQTGphdmEvbGFuZy9Mb25nO0wAD2FwcHJvdmFsUHJvZ3JhbXQA" +
            "KUxjb20vYWxnb3JhbmQvYWxnb3Nkay9jcnlwdG8vVEVBTFByb2dyYW07TAALYXNzZXRBbW91bnRxAH4AAkwADGFzc2V0Q2xvc2VUb3QAJUxj" +
            "b20vYWxnb3JhbmQvYWxnb3Nkay9jcnlwdG8vQWRkcmVzcztMAA1hc3NldEZyZWV6ZUlEcQB+AAJMAAphc3NldEluZGV4cQB+AAJMAAthc3Nl" +
            "dFBhcmFtc3QALkxjb20vYWxnb3JhbmQvYWxnb3Nkay90cmFuc2FjdGlvbi9Bc3NldFBhcmFtcztMAA1hc3NldFJlY2VpdmVycQB+AAVMAAth" +
            "c3NldFNlbmRlcnEAfgAFTAANYm94UmVmZXJlbmNlc3EAfgABTAARY2xlYXJTdGF0ZVByb2dyYW1xAH4ABEwAEGNsb3NlUmVtYWluZGVyVG9x" +
            "AH4ABUwACmV4dHJhUGFnZXNxAH4AA0wAA2ZlZXEAfgACTAAKZmlyc3RWYWxpZHEAfgACTAALZm9yZWlnbkFwcHNxAH4AAUwADWZvcmVpZ25B" +
            "c3NldHNxAH4AAUwADGZyZWV6ZVRhcmdldHEAfgAFTAALZ2VuZXNpc0hhc2h0ACRMY29tL2FsZ29yYW5kL2FsZ29zZGsvY3J5cHRvL0RpZ2Vz" +
            "dDtMAAlnZW5lc2lzSUR0ABJMamF2YS9sYW5nL1N0cmluZztMABFnbG9iYWxTdGF0ZVNjaGVtYXQAKExjb20vYWxnb3JhbmQvYWxnb3Nkay9s" +
            "b2dpYy9TdGF0ZVNjaGVtYTtMAAVncm91cHEAfgAHTAAPaGVhcnRiZWF0RmllbGRzdAA1TGNvbS9hbGdvcmFuZC9hbGdvc2RrL3RyYW5zYWN0" +
            "aW9uL0hlYXJ0YmVhdFR4bkZpZWxkcztMAAlsYXN0VmFsaWRxAH4AAlsABWxlYXNldAACW0JMABBsb2NhbFN0YXRlU2NoZW1hcQB+AAlbAARu" +
            "b3RlcQB+AAtMAAxvbkNvbXBsZXRpb250ADtMY29tL2FsZ29yYW5kL2FsZ29zZGsvdHJhbnNhY3Rpb24vVHJhbnNhY3Rpb24kT25Db21wbGV0" +
            "aW9uO0wACHJlY2VpdmVycQB+AAVMAA1yZWplY3RWZXJzaW9ucQB+AANMAAdyZWtleVRvcQB+AAVMAAtzZWxlY3Rpb25QS3QAKkxjb20vYWxn" +
            "b3JhbmQvYWxnb3Nkay9jcnlwdG8vVlJGUHVibGljS2V5O0wABnNlbmRlcnEAfgAFTAAKc3RhdGVQcm9vZnQAD0xqYXZhL3V0aWwvTWFwO0wA" +
            "DXN0YXRlUHJvb2ZLZXl0ACxMY29tL2FsZ29yYW5kL2FsZ29zZGsvY3J5cHRvL01lcmtsZVZlcmlmaWVyO0wAEXN0YXRlUHJvb2ZNZXNzYWdl" +
            "cQB+AA5MAA5zdGF0ZVByb29mVHlwZXQAE0xqYXZhL2xhbmcvSW50ZWdlcjtMAAR0eXBldAAzTGNvbS9hbGdvcmFuZC9hbGdvc2RrL3RyYW5z" +
            "YWN0aW9uL1RyYW5zYWN0aW9uJFR5cGU7TAAJdm90ZUZpcnN0cQB+AAJMAA92b3RlS2V5RGlsdXRpb25xAH4AAkwACHZvdGVMYXN0cQB+AAJM" +
            "AAZ2b3RlUEt0ADRMY29tL2FsZ29yYW5kL2FsZ29zZGsvY3J5cHRvL1BhcnRpY2lwYXRpb25QdWJsaWNLZXk7TAAJeGZlckFzc2V0cQB+AAJ4" +
            "cAAAc3IAE2phdmEudXRpbC5BcnJheUxpc3R4gdIdmcdhnQMAAUkABHNpemV4cAAAAAB3BAAAAAB4c3EAfgAUAAAAAHcEAAAAAHhzcgAUamF2" +
            "YS5tYXRoLkJpZ0ludGVnZXKM/J8fqTv7HQMABkkACGJpdENvdW50SQAJYml0TGVuZ3RoSQATZmlyc3ROb256ZXJvQnl0ZU51bUkADGxvd2Vz" +
            "dFNldEJpdEkABnNpZ251bVsACW1hZ25pdHVkZXEAfgALeHIAEGphdmEubGFuZy5OdW1iZXKGrJUdC5TgiwIAAHhw///////////////+////" +
            "/gAAAAF1cgACW0Ks8xf4BghU4AIAAHhwAAAAAhOIeHNxAH4AFAAAAAB3BAAAAAB4c3IADmphdmEubGFuZy5Mb25nO4vkkMyPI98CAAFKAAV2" +
            "YWx1ZXhxAH4AGAAAAAAAAAAAcHNxAH4AF////////////////v////4AAAAAdXEAfgAaAAAAAHhzcgAjY29tLmFsZ29yYW5kLmFsZ29zZGsu" +
            "Y3J5cHRvLkFkZHJlc3PHBogIk9kt2QIAAVsABWJ5dGVzcQB+AAt4cHVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AHEAfgAfcQB+AB9zcgAsY29tLmFsZ29yYW5kLmFsZ29zZGsudHJhbnNhY3Rpb24uQXNzZXRQYXJhbXML0UYkd2wxCAIAC1oAEmFzc2V0RGVm" +
            "YXVsdEZyb3plbkwADWFzc2V0Q2xhd2JhY2txAH4ABUwADWFzc2V0RGVjaW1hbHNxAH4AEEwAC2Fzc2V0RnJlZXplcQB+AAVMAAxhc3NldE1h" +
            "bmFnZXJxAH4ABUwACWFzc2V0TmFtZXEAfgAITAAMYXNzZXRSZXNlcnZlcQB+AAVMAAphc3NldFRvdGFscQB+AAJMAA1hc3NldFVuaXROYW1l" +
            "cQB+AAhbAAxtZXRhZGF0YUhhc2hxAH4AC0wAA3VybHEAfgAIeHAAc3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAAAAc3IAEWphdmEubGFuZy5JbnRlZ2VyEuKgpPeBhzgCAAFJAAV2YWx1ZXhxAH4AGAAAAABzcQB+ACF1cQB+ABoAAAAgAAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAABzcQB+ACF1cQB+ABoAAAAgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAB0AABzcQB+ACF1" +
            "cQB+ABoAAAAgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABxAH4AH3EAfgAucHEAfgAuc3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3EAfgAUAAAA" +
            "AHcEAAAAAHhwc3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAcQB+AB5zcQB+ABf///////////////7/" +
            "///+AAAAAXVxAH4AGgAAAAID6HhzcQB+ABf///////////////7////+AAAAAXVxAH4AGgAAAAID6HhzcQB+ABQAAAAAdwQAAAAAeHNxAH4A" +
            "FAAAAAB3BAAAAAB4c3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3IAImNvbS5hbGdvcmFuZC5hbGdv" +
            "c2RrLmNyeXB0by5EaWdlc3T3NmkT5MIcRAIAAVsABWJ5dGVzcQB+AAt4cHVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAHEAfgAuc3IAJmNvbS5hbGdvcmFuZC5hbGdvc2RrLmxvZ2ljLlN0YXRlU2NoZW1hkR3lO10Uj1QCAAJMAAxudW1CeXRlU2xpY2VxAH4A" +
            "AkwAB251bVVpbnRxAH4AAnhwcQB+AB9xAH4AH3NxAH4AQHVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHNyADNj" +
            "b20uYWxnb3JhbmQuYWxnb3Nkay50cmFuc2FjdGlvbi5IZWFydGJlYXRUeG5GaWVsZHPiu9Fjb5CZNAIABUwACWhiQWRkcmVzc3EAfgAFTAAN" +
            "aGJLZXlEaWx1dGlvbnEAfgACTAAHaGJQcm9vZnQAMUxjb20vYWxnb3JhbmQvYWxnb3Nkay90cmFuc2FjdGlvbi9IZWFydGJlYXRQcm9vZjtb" +
            "AAZoYlNlZWRxAH4AC0wACGhiVm90ZUlEcQB+ABJ4cHNxAH4AIXVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHEA" +
            "fgAfc3IAL2NvbS5hbGdvcmFuZC5hbGdvc2RrLnRyYW5zYWN0aW9uLkhlYXJ0YmVhdFByb29mxvDFoHAy9X8CAAVMAAJwa3QALkxjb20vYWxn" +
            "b3JhbmQvYWxnb3Nkay9jcnlwdG8vRWQyNTUxOVB1YmxpY0tleTtMAAZwazFTaWd0ACdMY29tL2FsZ29yYW5kL2FsZ29zZGsvY3J5cHRvL1Np" +
            "Z25hdHVyZTtMAANwazJxAH4ATUwABnBrMlNpZ3EAfgBOTAADc2lncQB+AE54cHNyACxjb20uYWxnb3JhbmQuYWxnb3Nkay5jcnlwdG8uRWQy" +
            "NTUxOVB1YmxpY0tledAoXvZzT7wOAgABWwAFYnl0ZXNxAH4AC3hwdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "c3IAJWNvbS5hbGdvcmFuZC5hbGdvc2RrLmNyeXB0by5TaWduYXR1cmWxz8JS+AWquQIAAVsABWJ5dGVzcQB+AAt4cHVxAH4AGgAAAEAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3EAfgBQdXEAfgAaAAAAIAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3EAfgBTdXEAfgAaAAAAQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABzcQB+AFN1cQB+ABoAAABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHNyADJjb20uYWxnb3Jh" +
            "bmQuYWxnb3Nkay5jcnlwdG8uUGFydGljaXBhdGlvblB1YmxpY0tleaxtQrKEeLGNAgABWwAFYnl0ZXNxAH4AC3hwdXEAfgAaAAAAIAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3EAfgAX///////////////+/////gAAAAF1cQB+ABoAAAACB9B4cHNxAH4AQ3EAfgAfcQB+" +
            "AB9wfnIAOWNvbS5hbGdvcmFuZC5hbGdvc2RrLnRyYW5zYWN0aW9uLlRyYW5zYWN0aW9uJE9uQ29tcGxldGlvbgAAAAAAAAAAEgAAeHIADmph" +
            "dmEubGFuZy5FbnVtAAAAAAAAAAASAAB4cHQABk5vT3BPQ3NxAH4AIXVxAH4AGgAAACCqmeVIUxnIzyjEAyWBNIZDypYcciMREEFq/4SRoixg" +
            "znEAfgAec3EAfgAhdXEAfgAaAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAc3IAKGNvbS5hbGdvcmFuZC5hbGdvc2RrLmNy" +
            "eXB0by5WUkZQdWJsaWNLZXmj6dITUByOCgIAAVsABWJ5dGVzcQB+AAt4cHVxAH4AGgAAACAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAHNxAH4AIXVxAH4AGgAAACC4cLlonsI9e6+hsIDHA4adj3sRuWX7Q92Rba1IfDcWO3BzcgAqY29tLmFsZ29yYW5kLmFsZ29zZGsuY3J5" +
            "cHRvLk1lcmtsZVZlcmlmaWVyieN8cIo9lXkCAAFbAAVieXRlc3EAfgALeHB1cQB+ABoAAABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHBwfnIAMWNvbS5hbGdvcmFuZC5hbGdvc2RrLnRyYW5zYWN0aW9uLlRyYW5z" +
            "YWN0aW9uJFR5cGUAAAAAAAAAABIAAHhxAH4AZHQAB1BheW1lbnRxAH4AH3EAfgAfcQB+AB9zcQB+AF11cQB+ABoAAAAgAAAAAAAAAAAAAAAA" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAABxAH4AHw==";

    @Test
    public void testReadsTransactionJavaSerializedByEarlierVersion() throws Exception {
        Transaction expected = Transaction.PaymentTransactionBuilder()
                .sender(new Address("XBYLS2E6YI6XXL5BWCAMOA4GTWHXWENZMX5UHXMRNWWUQ7BXCY5WC5TEPA"))
                .receiver(new Address("VKM6KSCTDHEM6KGEAMSYCNEGIPFJMHDSEMIRAQLK76CJDIRMMDHKAIRMFQ"))
                .amount(5000)
                .flatFee(1000)
                .firstValid(1000)
                .lastValid(2000)
                .genesisHash(new byte[32])
                .build();

        Transaction actual;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(JAVA_SERIALIZED_PAYMENT)))) {
            actual = (Transaction) in.readObject();
        }

        assertEqual(actual, expected);
        assertThat(actual.heartbeatFields.hbChallengeDiscount).isFalse();
    }
}
