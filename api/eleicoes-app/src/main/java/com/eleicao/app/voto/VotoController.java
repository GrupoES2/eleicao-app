package com.eleicao.app.voto;

import com.eleicao.app.auth.TokenService;
import com.eleicao.app.candidato.Candidato;
import com.eleicao.app.candidato.CandidatoRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/eleicoes/{eleicaoId}/votos")
public class VotoController {

    private final VotoRepository votos;
    private final CandidatoRepository candidatos;
    private final TokenService tokenService;

    public VotoController(VotoRepository votos, CandidatoRepository candidatos, TokenService tokenService) {
        this.votos = votos;
        this.candidatos = candidatos;
        this.tokenService = tokenService;
    }

    @PostMapping
    public ResponseEntity<?> registrar(@PathVariable Long eleicaoId, 
                                       @RequestBody Map<String, Long> body,
                                       HttpServletRequest request) {
        Long idLogado = pegarIdDoToken(request);
        Long candidatoId = body.get("candidatoId");
        
        Candidato cand = candidatos.findById(candidatoId).orElseThrow();
        
        if (votos.existsByEleicaoIdAndEleitorIdAndCargo(eleicaoId, idLogado, cand.getCargo().name())) {
            return ResponseEntity.badRequest().body(Map.of("erro", "Você já votou neste cargo nesta eleição"));
        }

        Voto v = new Voto();
        v.setEleicaoId(eleicaoId);
        v.setCandidatoId(candidatoId);
        v.setEleitorId(idLogado);
        v.setCargo(cand.getCargo().name());
        votos.save(v);

        return ResponseEntity.ok(Map.of("confirmado", true));
    }

    @GetMapping("/meus-votos")
    public ResponseEntity<?> meusVotos(@PathVariable Long eleicaoId, HttpServletRequest request) {
        Long idLogado = pegarIdDoToken(request);

        java.util.List<String> cargosVotados = votos.findAll().stream()
                .filter(v -> v.getEleicaoId().equals(eleicaoId) && v.getEleitorId().equals(idLogado))
                .map(v -> v.getCargo())
                .toList();
                
        return ResponseEntity.ok(cargosVotados);
    }

    // Método auxiliar para ler o ID direto do Token (igual fizemos no Perfil)
    private Long pegarIdDoToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new RuntimeException("Token não enviado");
        }
        String token = authHeader.substring(7);
        return tokenService.validar(token)
                .orElseThrow(() -> new RuntimeException("Token inválido"))
                .id();
    }
}