package com.finances.auth.api;

import java.util.Map;

public interface JwksProvider {

  Map<String, Object> publicKey();
}
