package com.acuimuestra.backend.service;

import java.util.List;
import java.util.Map;

public interface EnviadorPush {
    void enviar(List<String> tokens, Map<String, String> datos);
}
