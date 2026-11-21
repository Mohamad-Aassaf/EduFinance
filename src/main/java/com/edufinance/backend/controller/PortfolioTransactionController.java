package com.edufinance.backend.controller;

import com.edufinance.backend.model.PortfolioTransaction;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.PortfolioTransactionRepository;
import com.edufinance.backend.repository.PerfilRepository;
import com.edufinance.backend.service.CotacaoService;
import com.edufinance.backend.service.RegraNegocioException;
import com.edufinance.backend.service.UsuarioAtualService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portfolio/transacoes")
@CrossOrigin(origins = "*")
public class PortfolioTransactionController {

    @Autowired
    private PortfolioTransactionRepository transactionRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private UsuarioAtualService usuarioAtual;

    @Autowired
    private CotacaoService cotacaoService;

    @Autowired
    private com.edufinance.backend.service.DesbloqueioService desbloqueioService;

    @GetMapping("/usuario/{usuarioId}")
    public List<PortfolioTransaction> getTransactionsByUsuario(@PathVariable Long usuarioId) {
        return transactionRepository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createTransaction(@RequestBody Map<String, Object> payload) {
        Perfil perfil = usuarioAtual.exigir();

        String stockCode;
        String transactionType;
        double quantity;
        try {
            stockCode = payload.get("stockCode").toString().trim().toUpperCase();
            transactionType = payload.get("transactionType").toString().toLowerCase();
            quantity = Double.parseDouble(payload.get("quantity").toString());
        } catch (Exception e) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Dados da operação inválidos.");
        }

        CotacaoService.Ativo ativo = cotacaoService.exigirAtivo(stockCode);
        boolean fracionado = "cripto".equals(ativo.classe());
        if ("buy".equals(transactionType)) {
            desbloqueioService.exigir(perfil, fracionado ? "cripto" : "mercado");
        }
        if ("buy".equals(transactionType) && cotacaoService.ehLegado(stockCode)) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, stockCode + " saiu do Mercado: dá para vender, mas não comprar.");
        }
        if (!Double.isFinite(quantity) || quantity <= 0 || (!fracionado && quantity != Math.floor(quantity))) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST,
                    fracionado ? "Informe uma quantidade maior que zero." : "Ações e fundos são negociados em unidades inteiras.");
        }
        quantity = fracionado ? Math.round(quantity * 1e8) / 1e8 : quantity;
        // O preço vem sempre do servidor, nunca da requisição
        double price = cotacaoService.precoAtual(stockCode);
        String stockName = ativo.nome();

        double totalValue = arredondar(quantity * price);

        if ("buy".equals(transactionType)) {
            if (perfil.getSaldoVirtual() < totalValue) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Saldo virtual insuficiente para a compra.");
            }
            perfil.setSaldoVirtual(arredondar(perfil.getSaldoVirtual() - totalValue));
        } else if ("sell".equals(transactionType)) {
            if (quantity > quantidadeEmCarteira(perfil.getId(), stockCode) + 1e-9) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Quantidade insuficiente de ações para vender.");
            }
            perfil.setSaldoVirtual(arredondar(perfil.getSaldoVirtual() + totalValue));
        } else {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Tipo de transação inválido. Use 'buy' ou 'sell'.");
        }

        PortfolioTransaction tx = new PortfolioTransaction();
        tx.setUsuarioId(perfil.getId());
        tx.setStockCode(stockCode);
        tx.setStockName(stockName);
        tx.setTransactionType(transactionType);
        tx.setQuantity(quantity);
        tx.setPricePerUnit(price);
        tx.setTotalValue(totalValue);
        tx.setCreatedAt(LocalDateTime.now());

        transactionRepository.save(tx);
        perfilRepository.save(perfil);

        return ResponseEntity.ok(Map.of(
            "transacao", tx,
            "saldoAtualizado", perfil.getSaldoVirtual(),
            "perfil", perfil
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> hideTransaction(@PathVariable Long id) {
        Perfil perfil = usuarioAtual.exigir();
        PortfolioTransaction tx = transactionRepository.findById(id)
                .filter(t -> t.getUsuarioId().equals(perfil.getId()))
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Operação não encontrada."));
        tx.setHidden(true);
        transactionRepository.save(tx);
        return ResponseEntity.noContent().build();
    }

    private double quantidadeEmCarteira(Long usuarioId, String stockCode) {
        double quantidade = 0;
        for (PortfolioTransaction tx : transactionRepository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId)) {
            if (tx.getStockCode().equals(stockCode)) {
                quantidade += "buy".equals(tx.getTransactionType()) ? tx.getQuantity() : -tx.getQuantity();
            }
        }
        return quantidade;
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }
}
