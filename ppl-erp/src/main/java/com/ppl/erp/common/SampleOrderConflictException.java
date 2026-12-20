package com.ppl.erp.common;

import com.ppl.erp.vo.SampleOrderConflictVO;

public class SampleOrderConflictException extends RuntimeException {

    private final SampleOrderConflictVO conflict;

    public SampleOrderConflictException(String message, SampleOrderConflictVO conflict) {
        super(message);
        this.conflict = conflict;
    }

    public SampleOrderConflictVO getConflict() {
        return conflict;
    }
}
