import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { CandidatoService } from '../../services/candidato';
import { EleicaoService } from '../../services/eleicao';
import { VotoService } from '../../services/voto';
import { AuthService } from '../../services/auth.service';
import { 
  IonContent, IonCard, IonCardHeader, IonCardTitle, IonCardContent, 
  IonButton, IonSpinner, IonList, IonItem, IonLabel, IonHeader, IonToolbar, IonTitle
} from '@ionic/angular';

@Component({
  selector: 'app-votacao',
  templateUrl: './votacao.page.html',
  styleUrls: ['./votacao.page.scss'],
  standalone: true,
  imports: [CommonModule, IonContent, IonCard, IonCardHeader, IonCardTitle, IonCardContent,
     IonButton, IonSpinner, IonList, IonItem, IonLabel, IonHeader, IonToolbar, IonTitle]
})
export class VotacaoPage implements OnInit {
  eleicoesAbertas: any[] = [];
  candidatos: any[] = [];
  cargosJaVotados: { [eleicaoId: number]: string[] } = {}; // Mantém local na sessão (não há rota no back pra isso)
  carregando = true;
  mensagem = '';

  constructor(
    private candidatoService: CandidatoService,
    private eleicaoService: EleicaoService,
    private votoService: VotoService,
    private authService: AuthService,
    private cd: ChangeDetectorRef
  ) {}

  ngOnInit() {
    this.carregarDados();
  }

 carregarDados() {
  this.carregando = true;
  this.cargosJaVotados = {}; 

  this.eleicaoService.listar().subscribe({
    next: (eleicoes) => {
      const abertas = eleicoes.filter((e: any) => e.status === 'ABERTA');

      this.candidatoService.listar().subscribe({
        next: (cands) => {
          this.candidatos = cands;
          this.eleicoesAbertas = [];
          
          if (abertas.length === 0) {
            this.carregando = false;
            this.cd.detectChanges();
            return;
          }

          let processadas = 0;

          abertas.forEach((eleicao: any) => {
            const candsDaEleicao = cands.filter((c: any) => c.eleicaoId === eleicao.id);
            const cargosUnicos = [...new Set(candsDaEleicao.map((c: any) => c.cargo))];

            // Vai no banco e busca o que esse eleitor já votou na eleição
            this.votoService.buscarMeusVotos(eleicao.id).subscribe({
              next: (votosBanco) => {
                this.cargosJaVotados[eleicao.id] = votosBanco; // Salva os cargos votados

                cargosUnicos.forEach((cargo: any) => {
                  this.eleicoesAbertas.push({ ...eleicao, cargo: cargo });
                });
                
                processadas++;
                if (processadas === abertas.length) this.finalizarCarregamento();
              },
              error: () => {
                cargosUnicos.forEach((cargo: any) => {
                  this.eleicoesAbertas.push({ ...eleicao, cargo: cargo });
                });
                processadas++;
                if (processadas === abertas.length) this.finalizarCarregamento();
              }
            });
          });
        },
        error: () => { this.carregando = false; this.cd.detectChanges(); }
      });
    },
    error: () => { this.carregando = false; this.cd.detectChanges(); }
  });
}

finalizarCarregamento() {
  this.carregando = false;
  this.cd.detectChanges();
}

  candidatosDoCargo(eleicaoId: number, cargo: string) {
    return this.candidatos.filter(c => c.cargo === cargo && c.eleicaoId === eleicaoId);
  }

  jaVotouNoCargo(eleicaoId: number, cargo: string): boolean {
  const votosDaEleicao = this.cargosJaVotados[eleicaoId] || [];
  return votosDaEleicao.includes(cargo);
  }

  votar(eleicao: any, candidato: any) {
  this.votoService.registrarVoto(eleicao.id, { candidatoId: candidato.id }).subscribe({
    next: () => {
      this.mensagem = `Voto registrado com sucesso!`;
      
      // Salva na memória o voto desta eleição
      if (!this.cargosJaVotados[eleicao.id]) {
        this.cargosJaVotados[eleicao.id] = [];
      }
      this.cargosJaVotados[eleicao.id].push(eleicao.cargo);

      this.cd.detectChanges();
      setTimeout(() => { this.mensagem = ''; this.cd.detectChanges(); }, 2000);
    },
    error: (err: any) => {
      console.error(err);
      alert('Erro ao registrar voto.');
    }
  });
}
}