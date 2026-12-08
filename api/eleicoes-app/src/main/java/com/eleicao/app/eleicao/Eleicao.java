package com.eleicao.app.eleicao;

import com.eleicao.app.erro.NegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

/** Uma eleicao: data, turno, janela de horario e situacao. Os cargos vem dos candidatos. */
@Entity
@Table(name = "eleicao")
public class Eleicao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private int turno;

    @Column(name = "horario_abertura", nullable = false)
    private LocalTime horarioAbertura;

    @Column(name = "horario_encerramento", nullable = false)
    private LocalTime horarioEncerramento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusEleicao status = StatusEleicao.AGENDADA;

    protected Eleicao() {
    }

    public Eleicao(LocalDate data, int turno, LocalTime horarioAbertura, LocalTime horarioEncerramento) {
        definirPeriodo(data, turno, horarioAbertura, horarioEncerramento);
    }

    /** Altera data, turno e horarios. So e permitido enquanto a eleicao esta AGENDADA. */
    public void definirPeriodo(LocalDate data, int turno, LocalTime abertura, LocalTime encerramento) {
        if (status != StatusEleicao.AGENDADA) {
            throw NegocioException.conflito("So e possivel alterar uma eleicao AGENDADA");
        }
        if (!encerramento.isAfter(abertura)) {
            throw new NegocioException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "O horario de encerramento deve ser posterior ao de abertura");
        }
        this.data = data;
        this.turno = turno;
        this.horarioAbertura = abertura;
        this.horarioEncerramento = encerramento;
    }

    /** AGENDADA para ABERTA. Somente o chefe chama isto, pelo servico. */
    public void abrir() {
        if (status != StatusEleicao.AGENDADA) {
            throw NegocioException.conflito("Somente uma eleicao AGENDADA pode ser aberta (situacao atual: " + status + ")");
        }
        status = StatusEleicao.ABERTA;
    }

    /** ABERTA para ENCERRADA. Depois disso nenhum voto e aceito. */
    public void encerrar() {
        if (status != StatusEleicao.ABERTA) {
            throw NegocioException.conflito("Somente uma eleicao ABERTA pode ser encerrada (situacao atual: " + status + ")");
        }
        status = StatusEleicao.ENCERRADA;
    }

    public Long getId() { return id; }
    public LocalDate getData() { return data; }
    public int getTurno() { return turno; }
    public LocalTime getHorarioAbertura() { return horarioAbertura; }
    public LocalTime getHorarioEncerramento() { return horarioEncerramento; }
    public StatusEleicao getStatus() { return status; }
}
