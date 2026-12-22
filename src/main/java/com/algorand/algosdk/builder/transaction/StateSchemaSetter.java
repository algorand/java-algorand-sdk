package com.algorand.algosdk.builder.transaction;

import com.algorand.algosdk.logic.StateSchema;

public interface StateSchemaSetter<T extends StateSchemaSetter<T>> {

    /**
     * LocalStateSchema sets limits on the number of strings and integers that may be stored in an account's LocalState.
     * for this application. The larger these limits are, the larger minimum balance must be maintained inside the
     * account of any users who opt into this application. The LocalStateSchema is immutable.
     */
    public T localStateSchema(StateSchema localStateSchema);

    /**
     * GlobalStateSchema sets limits on the number of strings and integers that may be stored in the GlobalState. The
     * larger these limits are, the larger minimum balance must be maintained (in order to 'pay' for the state that can
     * be used). The GlobalStateSchema may also be changed during an application update.
     *
     * The minimum balance for the global state schema and extra pages is held by the creator's account at creation. An
     * update that sets these sizes moves that whole requirement to the account sending the update.
     *
     * Note: on an update, a non-zero global state schema or extraPages installs both sizes and zeroes the one
     * left out, so pass the current value of a size that should not change. Leaving both out keeps the current
     * sizes.
     */
    public T globalStateSchema(StateSchema globalStateSchema);

    /**
     * extraPages allows you to rent extra program pages for the application. Each extra page grants 2048 extra
     * bytes of program size available to the approval and clear state programs. extraPages may also be changed during an application update.
     * It must be a non-negative integer; the maximum (currently 7) is enforced by the network.
     *
     * The minimum balance for the global state schema and extra pages is held by the creator's account at creation. An
     * update that sets these sizes moves that whole requirement to the account sending the update.
     *
     * Program bytes beyond the network's fee-free allowance (currently 8192 for the approval and clear state programs
     * combined) incur a per-byte fee surcharge enforced by the node, which fee-per-byte pricing may underpay - use
     * simulate to determine the required fee.
     *
     * Note: on an update, a non-zero global state schema or extraPages installs both sizes and zeroes the one
     * left out, so pass the current value of a size that should not change. Leaving both out keeps the current
     * sizes.
     */
    public T extraPages(Long extraPages);
}
