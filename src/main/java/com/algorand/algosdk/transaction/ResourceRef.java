package com.algorand.algosdk.transaction;

import com.algorand.algosdk.crypto.Address;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Arrays;

/**
 * ResourceRef is a reference to a resource in an application call transaction.
 * It can reference different types of resources like accounts, assets, applications, holdings, locals, or boxes.
 * At most one resource type should be set per ResourceRef instance. An empty
 * ResourceRef is meaningful: it requests a box I/O quota bump without naming a
 * resource, and encodes canonically as an empty map.
 *
 * The canonical encoding omits zero values (id or index 0, empty name, zero
 * address, all-zero compound reference). Fields keep such values as they were
 * set, but encoding, equality and isEmpty() treat them as absent.
 */
@JsonInclude(value = JsonInclude.Include.CUSTOM, valueFilter = ResourceRef.ZeroFilter.class)
public class ResourceRef {

    private static final Address ZERO_ADDRESS = new Address();

    @JsonProperty("d")
    public Address address;
    
    @JsonProperty("s")  
    public Long asset;
    
    @JsonProperty("p")
    public Long app;
    
    @JsonProperty("h")
    public HoldingRef holding;
    
    @JsonProperty("l")
    public LocalsRef locals;
    
    @JsonProperty("b")
    public BoxRef box;

    /**
     * Default constructor for ResourceRef.
     */
    public ResourceRef() {}

    /**
     * JsonCreator constructor for ResourceRef deserialization.
     * Empty ResourceRef objects (all fields null) are converted to empty box references,
     * which encode as an empty map.
     */
    @JsonCreator
    public ResourceRef(
            @JsonProperty("d") byte[] address,
            @JsonProperty("s") Long asset,
            @JsonProperty("p") Long app,
            @JsonProperty("h") HoldingRef holding,
            @JsonProperty("l") LocalsRef locals,
            @JsonProperty("b") BoxRef box) {
        if (address != null) {
            this.address = new Address(address);
        }
        this.asset = asset;
        this.app = app;
        this.holding = holding;
        this.locals = locals;
        this.box = box;

        // Handle empty ResourceRef objects by converting to empty box references
        if (address == null && asset == null && app == null &&
            holding == null && locals == null && box == null) {
            this.box = new BoxRef(0L, new byte[0]);
        }
    }

    /**
     * Create a ResourceRef for an account address. The zero (empty) address
     * encodes as the empty reference.
     */
    public static ResourceRef forAddress(Address address) {
        ResourceRef ref = new ResourceRef();
        ref.address = address;
        return ref;
    }

    /**
     * Create a ResourceRef for an asset. An asset id of 0 encodes as the
     * empty reference.
     */
    public static ResourceRef forAsset(long assetId) {
        ResourceRef ref = new ResourceRef();
        ref.asset = assetId;
        return ref;
    }

    /**
     * Create a ResourceRef for an application. An app id of 0 encodes as the
     * empty reference.
     */
    public static ResourceRef forApp(long appId) {
        ResourceRef ref = new ResourceRef();
        ref.app = appId;
        return ref;
    }

    /**
     * Create a ResourceRef for a holding reference.
     */
    public static ResourceRef forHolding(HoldingRef holdingRef) {
        ResourceRef ref = new ResourceRef();
        ref.holding = holdingRef;
        return ref;
    }

    /**
     * Create a ResourceRef for a locals reference.
     */
    public static ResourceRef forLocals(LocalsRef localsRef) {
        ResourceRef ref = new ResourceRef();
        ref.locals = localsRef;
        return ref;
    }

    /**
     * Create a ResourceRef for a box reference.
     */
    public static ResourceRef forBox(BoxRef boxRef) {
        ResourceRef ref = new ResourceRef();
        ref.box = boxRef;
        return ref;
    }

    /**
     * Create an empty ResourceRef. An empty reference requests a box I/O quota
     * bump without naming a resource.
     */
    public static ResourceRef forEmpty() {
        return forBox(new BoxRef(0L, new byte[0]));
    }

    /**
     * Check if this ResourceRef is empty: no resource type is set to a non-zero
     * value, so it encodes as an empty map.
     */
    @JsonIgnore
    public boolean isEmpty() {
        return isZero(address) && isZero(asset) && isZero(app) &&
               isZero(holding) && isZero(locals) && isZero(box);
    }

    /**
     * Validate that at most one resource type is set to a non-zero value. An empty ResourceRef is
     * valid: it requests a box I/O quota bump without naming a resource.
     * @throws IllegalStateException if multiple resource types are set
     */
    @JsonIgnore
    public void validate() {
        int setCount = 0;
        if (!isZero(address)) setCount++;
        if (!isZero(asset)) setCount++;
        if (!isZero(app)) setCount++;
        if (!isZero(holding)) setCount++;
        if (!isZero(locals)) setCount++;
        if (!isZero(box)) setCount++;

        if (setCount > 1) {
            throw new IllegalStateException("ResourceRef can only have one resource type set");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ResourceRef that = (ResourceRef) o;
        return sameValue(address, that.address) &&
               sameValue(asset, that.asset) &&
               sameValue(app, that.app) &&
               sameValue(holding, that.holding) &&
               sameValue(locals, that.locals) &&
               sameValue(box, that.box);
    }

    @Override
    public int hashCode() {
        return hash(address, asset, app, holding, locals, box);
    }

    @Override
    public String toString() {
        return "ResourceRef{" +
                "address=" + address +
                ", asset=" + asset +
                ", app=" + app +
                ", holding=" + holding +
                ", locals=" + locals +
                ", box=" + box +
                '}';
    }

    /** Whether the canonical encoding omits this field value. */
    private static boolean isZero(Object value) {
        if (value == null) return true;
        if (value instanceof Long) return (Long) value == 0;
        if (value instanceof byte[]) return ((byte[]) value).length == 0;
        if (value instanceof Address) return value.equals(ZERO_ADDRESS);
        if (value instanceof HoldingRef) {
            HoldingRef ref = (HoldingRef) value;
            return isZero(ref.addressIndex) && isZero(ref.assetIndex);
        }
        if (value instanceof LocalsRef) {
            LocalsRef ref = (LocalsRef) value;
            return isZero(ref.addressIndex) && isZero(ref.appIndex);
        }
        if (value instanceof BoxRef) {
            BoxRef ref = (BoxRef) value;
            return isZero(ref.index) && isZero(ref.name);
        }
        return false;
    }

    /** Equality of field values, where null and zero are the same. */
    private static boolean sameValue(Object a, Object b) {
        return isZero(a) ? isZero(b) : a.equals(b);
    }

    /** Hash of field values, consistent with sameValue. */
    private static int hash(Object... values) {
        int result = 1;
        for (Object value : values) {
            result = 31 * result + (isZero(value) ? 0 : value.hashCode());
        }
        return result;
    }

    /**
     * Jackson inclusion filter: a property is omitted when the filter equals its value.
     * Public so restrictive mapper settings can still instantiate it.
     */
    public static class ZeroFilter {
        public ZeroFilter() {}

        @Override
        public boolean equals(Object value) {
            return isZero(value);
        }

        @Override
        public int hashCode() {
            return 0;
        }
    }

    /**
     * HoldingRef represents a reference to an asset holding of an account.
     * Both fields are indices into the Access array, matching the Go implementation.
     */
    @JsonInclude(value = JsonInclude.Include.CUSTOM, valueFilter = ZeroFilter.class)
    public static class HoldingRef {
        @JsonProperty("d")
        public Long addressIndex;  // Index into Access array (0 = sender)

        @JsonProperty("s")
        public Long assetIndex;    // Index into Access array

        public HoldingRef() {}

        @JsonCreator
        public HoldingRef(
                @JsonProperty("d") Long addressIndex,
                @JsonProperty("s") Long assetIndex) {
            this.addressIndex = addressIndex == null ? 0L : addressIndex;
            this.assetIndex = assetIndex == null ? 0L : assetIndex;
        }

        public HoldingRef(long addressIndex, long assetIndex) {
            this.addressIndex = addressIndex;
            this.assetIndex = assetIndex;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            HoldingRef that = (HoldingRef) o;
            return sameValue(addressIndex, that.addressIndex) && sameValue(assetIndex, that.assetIndex);
        }

        @Override
        public int hashCode() {
            return hash(addressIndex, assetIndex);
        }

        @Override
        public String toString() {
            return "HoldingRef{" +
                    "addressIndex=" + addressIndex +
                    ", assetIndex=" + assetIndex +
                    '}';
        }
    }

    /**
     * LocalsRef represents a reference to the local state of an account for an application.
     * Both fields are indices into the Access array, matching the Go implementation.
     */
    @JsonInclude(value = JsonInclude.Include.CUSTOM, valueFilter = ZeroFilter.class)
    public static class LocalsRef {
        @JsonProperty("d")
        public Long addressIndex;  // Index into Access array (0 = sender)

        @JsonProperty("p")
        public Long appIndex;      // Index into Access array (0 = current app)

        public LocalsRef() {}

        @JsonCreator
        public LocalsRef(
                @JsonProperty("d") Long addressIndex,
                @JsonProperty("p") Long appIndex) {
            this.addressIndex = addressIndex == null ? 0L : addressIndex;
            this.appIndex = appIndex == null ? 0L : appIndex;
        }

        public LocalsRef(long addressIndex, long appIndex) {
            this.addressIndex = addressIndex;
            this.appIndex = appIndex;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            LocalsRef that = (LocalsRef) o;
            return sameValue(addressIndex, that.addressIndex) && sameValue(appIndex, that.appIndex);
        }

        @Override
        public int hashCode() {
            return hash(addressIndex, appIndex);
        }

        @Override
        public String toString() {
            return "LocalsRef{" +
                    "addressIndex=" + addressIndex +
                    ", appIndex=" + appIndex +
                    '}';
        }
    }

    /**
     * BoxRef represents a reference to a box of an application.
     * The index field references the application in the Access array.
     */
    @JsonInclude(value = JsonInclude.Include.CUSTOM, valueFilter = ZeroFilter.class)
    public static class BoxRef {
        @JsonProperty("i")
        public Long index;        // Index into Access array (0 = current app)

        @JsonProperty("n")
        public byte[] name;

        public BoxRef() {}

        @JsonCreator
        public BoxRef(
                @JsonProperty("i") Long index,
                @JsonProperty("n") byte[] name) {
            this.index = index == null ? 0L : index;
            this.name = name == null ? new byte[0] : Arrays.copyOf(name, name.length);
        }

        public BoxRef(long index, byte[] name) {
            this.index = index;
            this.name = name == null ? new byte[0] : Arrays.copyOf(name, name.length);
        }

        @JsonIgnore
        public byte[] getName() {
            return name == null ? new byte[0] : Arrays.copyOf(name, name.length);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            BoxRef boxRef = (BoxRef) o;
            return sameValue(index, boxRef.index) && Arrays.equals(getName(), boxRef.getName());
        }

        @Override
        public int hashCode() {
            return 31 * hash(index) + Arrays.hashCode(getName());
        }

        @Override
        public String toString() {
            return "BoxRef{" +
                    "index=" + index +
                    ", name=" + Arrays.toString(name) +
                    '}';
        }
    }
}
