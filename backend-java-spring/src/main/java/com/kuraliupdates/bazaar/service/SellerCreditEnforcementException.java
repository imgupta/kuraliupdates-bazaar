package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;

/** A committed, audited seller-credit decision that prevents only a new order acceptance. */
public class SellerCreditEnforcementException extends ApiException {
    public SellerCreditEnforcementException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
