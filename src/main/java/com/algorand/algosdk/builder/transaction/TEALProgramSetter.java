package com.algorand.algosdk.builder.transaction;

import com.algorand.algosdk.crypto.TEALProgram;

public interface TEALProgramSetter<T extends TEALProgramSetter<T>> {
    
    /**
     * ApprovalProgram determines whether or not this ApplicationCall transaction will be approved or not.
     *
     * Bytes beyond the network's fee-free allowance (currently 8192 for the approval and clear state programs combined)
     * incur a per-byte fee surcharge enforced by the node, which fee-per-byte pricing may underpay - use simulate to
     * determine the required fee.
     */
    public T approvalProgram(TEALProgram approvalProgram);

    /**
     * ClearStateProgram executes when a clear state ApplicationCall transaction is executed. This program may not
     * reject the transaction, only update state.
     *
     * Bytes beyond the network's fee-free allowance (currently 8192 for the approval and clear state programs combined)
     * incur a per-byte fee surcharge enforced by the node, which fee-per-byte pricing may underpay - use simulate to
     * determine the required fee.
     */
    public T clearStateProgram(TEALProgram clearStateProgram);
}
