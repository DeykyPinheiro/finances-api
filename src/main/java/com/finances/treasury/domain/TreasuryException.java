package com.finances.treasury.domain;

import com.finances.shared.api.exception.BusinessException;

public class TreasuryException extends BusinessException {
  public TreasuryException(String message) {
    super(message);
  }
}
