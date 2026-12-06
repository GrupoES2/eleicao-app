package com.eleicao.votacao.replica;

import com.eleicao.votacao.replica.EventosInternos.Aplicacao;
import com.eleicao.votacao.replica.EventosInternos.CandidatoEvento;
import com.eleicao.votacao.replica.EventosInternos.Contagem;
import com.eleicao.votacao.replica.EventosInternos.EleicaoEvento;
import com.eleicao.votacao.replica.EventosInternos.EleitorEvento;
import com.eleicao.votacao.replica.EventosInternos.PossuiVotos;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** API de maquina, protegida por X-Chave-Interna. Fica fora da documentacao publica. */
@Hidden
@RestController
@RequestMapping("/interno")
public class InternoController {

    private final ReplicaService replica;

    public InternoController(ReplicaService replica) {
        this.replica = replica;
    }

    @PutMapping("/eleicoes/{id}")
    public Aplicacao eleicao(@PathVariable Long id, @Valid @RequestBody EleicaoEvento evento) {
        return new Aplicacao(replica.aplicarEleicao(id, evento.status(), evento.ocorridoEm()));
    }

    @GetMapping("/eleicoes/{id}/contagem")
    public Contagem contagem(@PathVariable Long id) {
        return replica.contar(id);
    }

    @PutMapping("/eleitores/{id}")
    public Aplicacao eleitor(@PathVariable Long id, @Valid @RequestBody EleitorEvento evento) {
        return new Aplicacao(replica.aplicarEleitor(id, false, evento.ocorridoEm()));
    }

    @DeleteMapping("/eleitores/{id}")
    public Aplicacao removerEleitor(@PathVariable Long id,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant ocorridoEm) {
        return new Aplicacao(replica.aplicarEleitor(id, true, ocorridoEm));
    }

    @PutMapping("/candidatos/{id}")
    public Aplicacao candidato(@PathVariable Long id, @Valid @RequestBody CandidatoEvento evento) {
        return new Aplicacao(replica.aplicarCandidato(id, evento));
    }

    @DeleteMapping("/candidatos/{id}")
    public Aplicacao removerCandidato(@PathVariable Long id,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant ocorridoEm) {
        return new Aplicacao(replica.removerCandidato(id, ocorridoEm));
    }

    @GetMapping("/candidatos/{id}/possui-votos")
    public PossuiVotos possuiVotos(@PathVariable Long id) {
        return new PossuiVotos(replica.candidatoPossuiVotos(id));
    }
}
