package com.projectlab.queue;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(long id) {
        super("Customer " + id + " was not found");
    }
}
