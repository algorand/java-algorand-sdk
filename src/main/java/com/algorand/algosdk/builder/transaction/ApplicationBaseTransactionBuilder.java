package com.algorand.algosdk.builder.transaction;

import com.algorand.algosdk.crypto.Address;
import com.algorand.algosdk.transaction.AccessConverter;
import com.algorand.algosdk.transaction.AppBoxReference;
import com.algorand.algosdk.transaction.AppResourceRef;
import com.algorand.algosdk.transaction.Transaction;
import com.algorand.algosdk.util.Encoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@SuppressWarnings("unchecked")
public abstract class ApplicationBaseTransactionBuilder<T extends ApplicationBaseTransactionBuilder<T>> extends TransactionBuilder<T> implements ApplicationCallReferencesSetter<T> {

    /**
     * Represents a holding reference for asset holdings of an account.
     */
    public static class HoldingReference {
        public final Address address;
        public final long assetId;

        public HoldingReference(Address address, long assetId) {
            this.address = address;
            this.assetId = assetId;
        }
    }

    /**
     * Represents a locals reference for local state of an account in an app.
     * An appId of 0 refers to the currently executing app.
     * During app creation, the network rejects an appId of 0 combined with an explicit (non-null, non-zero) address.
     */
    public static class LocalsReference {
        public final Address address;
        public final long appId;

        public LocalsReference(Address address, long appId) {
            this.address = address;
            this.appId = appId;
        }
    }
    private Transaction.OnCompletion onCompletion;
    private List<byte[]> applicationArgs;
    private List<Address> accounts;
    private List<Long> foreignApps;
    private List<Long> foreignAssets;
    private List<AppBoxReference> appBoxReferences;
    private List<HoldingReference> holdings;
    private List<LocalsReference> locals;
    private int emptyRefs = 0;
    private Long applicationId;
    private Long rejectVersion;
    private boolean useAccess = false;

    /**
     * All application calls use this type, so no need to make this private. This constructor should always be called.
     */
    protected ApplicationBaseTransactionBuilder() {
        super(Transaction.Type.ApplicationCall);
    }

    @Override
    protected void applyTo(Transaction txn) {
        // Global requirements
        Objects.requireNonNull(onCompletion, "OnCompletion is required, please file a bug report.");
        Objects.requireNonNull(applicationId);

        // Check if advanced features are being used
        boolean hasAdvancedFeatures = (holdings != null && !holdings.isEmpty()) ||
                                     (locals != null && !locals.isEmpty()) ||
                                     emptyRefs > 0;

        if (useAccess) {
            // Using access field mode - translate all references into access list
            List<AppResourceRef> allRefs = new ArrayList<>();

            if (accounts != null && !accounts.isEmpty()) {
                for (Address account : accounts) {
                    allRefs.add(AppResourceRef.forAddress(account));
                }
            }

            // References are collected in the same category order as the other
            // SDKs: accounts, assets, apps, holdings, locals, boxes. Reordering
            // changes the encoded bytes and therefore TxIDs and group IDs.
            // The resulting lists are not always byte-identical across SDKs:
            // for locals, py and go list a missing app before a missing address
            // (this SDK and js list the address first), and the other SDKs
            // collapse repeated zero asset or app ids into one empty reference.
            if (foreignAssets != null && !foreignAssets.isEmpty()) {
                for (Long assetId : foreignAssets) {
                    allRefs.add(AppResourceRef.forAsset(assetId));
                }
            }

            if (foreignApps != null && !foreignApps.isEmpty()) {
                for (Long appId : foreignApps) {
                    allRefs.add(AppResourceRef.forApp(appId));
                }
            }

            if (holdings != null && !holdings.isEmpty()) {
                for (HoldingReference holdingRef : holdings) {
                    allRefs.add(AppResourceRef.forHolding(holdingRef.address, holdingRef.assetId));
                }
            }

            if (locals != null && !locals.isEmpty()) {
                for (LocalsReference localsRef : locals) {
                    allRefs.add(AppResourceRef.forLocals(localsRef.address, localsRef.appId));
                }
            }

            if (appBoxReferences != null && !appBoxReferences.isEmpty()) {
                for (AppBoxReference boxRef : appBoxReferences) {
                    allRefs.add(AppResourceRef.forBox(boxRef.getAppId(), boxRef.getName()));
                }
            }

            for (int i = 0; i < emptyRefs; i++) {
                allRefs.add(AppResourceRef.forEmpty());
            }

            txn.access = AccessConverter.convertToResourceRefs(allRefs, sender, applicationId);

        } else {
            // Using legacy fields mode
            if (hasAdvancedFeatures) {
                throw new IllegalArgumentException(
                    "Holdings, locals, and empty references require useAccess=true as they cannot be represented in legacy transaction format"
                );
            }

            // Use legacy fields directly
            if (accounts != null) txn.accounts = accounts;
            if (foreignApps != null) txn.foreignApps = foreignApps;
            if (foreignAssets != null) txn.foreignAssets = foreignAssets;
            if (appBoxReferences != null) txn.boxReferences = convertBoxes(appBoxReferences, foreignApps, applicationId);
        }

        // Set common fields
        if (applicationId != null) txn.applicationId = applicationId;
        if (onCompletion != null) txn.onCompletion = onCompletion;
        if (applicationArgs != null) txn.applicationArgs = applicationArgs;
        if (rejectVersion != null) txn.rejectVersion = rejectVersion;
    }

    @Override
    public T applicationId(Long applicationId) {
        this.applicationId = applicationId;
        return (T) this;
    }

    /**
     * This is the faux application type used to distinguish different application actions. Specifically, OnCompletion
     * specifies what side effects this transaction will have if it successfully makes it into a block.
     */
    protected T onCompletion(Transaction.OnCompletion onCompletion) {
        this.onCompletion = onCompletion;
        return (T) this;
    }

    /**
     * ApplicationArgs lists some transaction-specific arguments accessible from application logic.
     *
     * Argument bytes beyond the network's fee-free allowance (currently 2048 in total across all arguments) incur a
     * per-byte fee surcharge enforced by the node, which fee-per-byte pricing may underpay - use simulate to determine
     * the required fee. Since consensus v42, the total across all arguments can be at most 16384 bytes.
     * Each individual argument can be at most 4096 bytes.
     */
    public T args(List<byte[]> args) {
        this.applicationArgs = args;
        return (T) this;
    }

    /**
     * ApplicationArgs lists some transaction-specific arguments accessible from application logic.
     *
     * Argument bytes beyond the network's fee-free allowance (currently 2048 in total across all arguments) incur a
     * per-byte fee surcharge enforced by the node, which fee-per-byte pricing may underpay - use simulate to determine
     * the required fee. Since consensus v42, the total across all arguments can be at most 16384 bytes.
     * Each individual argument can be at most 4096 bytes.
     *
     * @param args List of Base64 encoded strings.
     */
    public T argsBase64Encoded(List<String> args) {
        List<byte[]> decodedArgs = new ArrayList<>();
        for (String arg : args) {
            decodedArgs.add(Encoder.decodeFromBase64(arg));
        }
        return this.args(decodedArgs);
    }

    @Override
    public T accounts(List<Address> accounts) {
        this.accounts = accounts;
        return (T) this;
    }

    @Override
    public T foreignApps(List<Long> foreignApps) {
        this.foreignApps = foreignApps;
        return (T) this;
    }

    @Override
    public T foreignAssets(List<Long> foreignAssets) {
        this.foreignAssets = foreignAssets;
        return (T) this;
    }

    private List<Transaction.BoxReference> convertBoxes(List<AppBoxReference> abrs, List<Long> foreignApps, Long curApp) {
        ArrayList<Transaction.BoxReference> xs = new ArrayList<>();
        for (AppBoxReference abr : abrs) {
            xs.add(Transaction.BoxReference.fromAppBoxReference(abr, foreignApps, curApp));
        }
        return xs;
    }

    public T boxReferences(List<AppBoxReference> boxReferences) {
        this.appBoxReferences = boxReferences;
        return (T) this;
    }

    /**
     * Set asset holding references that need to be accessible in this transaction.
     * Holdings references allow the transaction to access asset balances of specific accounts.
     *
     * A null or zero (empty) address means the sender.
     * An explicit address, even one equal to the sender, is listed in the access list and uses one of its limited
     * slots; pass a null or zero address for the sender to avoid that.
     *
     * Note: Holdings references are only available when useAccess=true as they cannot be
     * represented in legacy transaction format.
     */
    public T holdings(List<HoldingReference> holdings) {
        this.holdings = holdings;
        return (T) this;
    }

    /**
     * Set local state references that need to be accessible in this transaction.
     * Locals references allow the transaction to access local state of specific accounts in specific apps.
     *
     * A null or zero (empty) address means the sender; an appId of 0 refers to the currently executing app.
     * During app creation, the network rejects an appId of 0 combined with an explicit (non-null, non-zero) address.
     * An explicit address, even one equal to the sender, is listed in the access list and uses one of its limited
     * slots; pass a null or zero address for the sender to avoid that.
     *
     * Note: Locals references are only available when useAccess=true as they cannot be
     * represented in legacy transaction format.
     */
    public T locals(List<LocalsReference> locals) {
        this.locals = locals;
        return (T) this;
    }

    /**
     * Add empty references to the access list. Each empty reference requests a
     * box I/O quota bump without naming a resource.
     *
     * Note: Empty references are only available when useAccess=true.
     */
    public T emptyRefs(int emptyRefs) {
        if (emptyRefs < 0) {
            throw new IllegalArgumentException("emptyRefs must be a non-negative integer");
        }
        this.emptyRefs = emptyRefs;
        return (T) this;
    }

    /**
     * Enable or disable translation of foreign references into the access field.
     *
     * When useAccess=true:
     * - All foreign references (accounts, foreignApps, foreignAssets, boxReferences) are translated
     *   into a unified access field instead of using separate legacy fields
     * - You can still use the same methods (accounts(), foreignApps(), etc.) - they will be translated
     * - Advanced features (holdings(), locals(), emptyRefs()) are also available
     * - Compatible with networks that support the access field consensus upgrade
     *
     * When useAccess=false (default):
     * - Uses legacy separate fields (accounts, foreignApps, foreignAssets, boxReferences)
     * - No translation occurs - references are placed directly in their respective fields
     * - Maintains backward compatibility with pre-consensus upgrade networks
     * - Advanced features (holdings(), locals(), emptyRefs()) are not allowed
     *
     * This design allows easy migration - just add .useAccess(true) to enable access field mode
     * while keeping your existing foreign reference method calls.
     *
     * The access list is ordered by category, regardless of the order in which the builder methods are called:
     * accounts, foreignAssets, foreignApps, holdings, locals, boxReferences, then emptyRefs. Within a category the
     * supplied order is kept. An account, asset or app that is only named by a holding, locals or box reference is
     * inserted immediately before the first reference that needs it (the address before the asset or app).
     * The app being called is not inserted, because references can name it without a list entry.
     *
     * Duplicate accounts, assets and apps are dropped, keeping the first occurrence, and null or zero (empty) addresses
     * in accounts are omitted because they mean the sender. Repeated holdings, locals, box and empty references are
     * kept, as are asset and app ids of 0, which encode as empty references.
     *
     * Positions in the access list may therefore not match the order in which references were supplied. This matters
     * for contracts or application arguments that index into the list. The order also differs from earlier SDK
     * versions, which placed foreignApps before foreignAssets and boxReferences before holdings and locals, and did not
     * drop duplicates. Earlier versions also collapsed an explicit address equal to the sender in a holding or locals
     * reference to index 0, while it is now listed and uses a slot. Pass null or the zero address to save the slot.
     *
     * @param useAccess true to translate references to access field, false to use legacy fields
     * @return this builder instance
     */
    public T useAccess(boolean useAccess) {
        this.useAccess = useAccess;
        return (T) this;
    }

    /**
     * Set the reject version for the application call.
     * The lowest application version for which this transaction should immediately fail.
     * 0 indicates that no version check should be performed.
     *
     * @param rejectVersion the minimum application version to reject
     * @return this builder instance
     */
    public T rejectVersion(Long rejectVersion) {
        this.rejectVersion = rejectVersion;
        return (T) this;
    }
}
