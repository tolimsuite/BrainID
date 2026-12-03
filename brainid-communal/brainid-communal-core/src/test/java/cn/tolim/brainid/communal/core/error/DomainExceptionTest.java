package cn.tolim.brainid.communal.core.error;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DomainExceptionTest {

    @Test
    void notFoundExceptionPreservesCodeAndMessage() {
        NotFoundException exception = new NotFoundException("ORDER_NOT_FOUND", "Order was not found");

        assertEquals("ORDER_NOT_FOUND", exception.getCode());
        assertEquals("Order was not found", exception.getMessage());
    }

    @Test
    void conflictExceptionPreservesCodeAndMessage() {
        ConflictException exception = new ConflictException("ORDER_ALREADY_EXISTS", "Order already exists");

        assertEquals("ORDER_ALREADY_EXISTS", exception.getCode());
        assertEquals("Order already exists", exception.getMessage());
    }

    @Test
    void validationExceptionPreservesCause() {
        IllegalArgumentException cause = new IllegalArgumentException("invalid");
        ValidationException exception =
                new ValidationException("ORDER_INVALID", "Order is invalid", cause);

        assertEquals("ORDER_INVALID", exception.getCode());
        assertEquals("Order is invalid", exception.getMessage());
        assertSame(cause, exception.getCause());
        assertInstanceOf(DomainException.class, exception);
    }
}
