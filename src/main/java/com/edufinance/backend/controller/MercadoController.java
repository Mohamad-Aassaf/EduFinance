package com.edufinance.backend.controller;

import com.edufinance.backend.service.CotacaoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/mercado")
public class MercadoController {

    private final CotacaoService cotacaoService;

    public MercadoController(CotacaoService cotacaoService) {
        this.cotacaoService = cotacaoService;
    }

    @GetMapping("/cotacoes")
    public Map<String, Object> cotacoes() {
        return Map.of("ativos", cotacaoService.listar(), "legado", cotacaoService.precosLegado());
    }
}
