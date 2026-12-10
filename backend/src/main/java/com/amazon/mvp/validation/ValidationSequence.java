package com.amazon.mvp.validation;

import jakarta.validation.GroupSequence;

/**
 * Ordered Bean Validation group sequence ensuring null, empty, blank, length, and pattern checks run sequentially.
 */
@GroupSequence({
        NotNullGroup.class,
        NotEmptyGroup.class,
        NotBlankGroup.class,
        LengthGroup.class,
        PatternGroup.class
})
public interface ValidationSequence {
}
