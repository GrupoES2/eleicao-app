import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ResultadoService } from '../../services/resultado';
import { EleicaoService } from '../../services/eleicao';
import { AuthService } from '../../services/auth.service';
import { 
  IonContent, IonCard, IonCardHeader, IonCardTitle, IonCardContent, 
  IonSpinner, IonBadge, IonRefresher, IonRefresherContent, IonButton, IonIcon, IonText,
  IonButtons, IonList, IonItem, IonLabel, IonHeader, IonToolbar, IonTitle,IonCardSubtitle
} from '@ionic/angular';
import { addIcons } from 'ionicons';
import { refreshOutline } from 'ionicons/icons';



@Component({
  selector: 'app-resultados',
  templateUrl: './resultados.page.html',
  styleUrls: ['./resultados.page.scss'],
  standalone: true,
  imports: [CommonModule, IonContent, IonCard, IonCardHeader, IonCardTitle, IonCardContent, IonSpinner, 
    IonBadge, IonRefresher, IonRefresherContent, IonButton, IonIcon, IonText, IonButtons, IonList, 
    IonItem, IonLabel, IonHeader, IonToolbar, IonTitle,IonCardSubtitle]
})
export class ResultadosPage implements OnInit {
  cargosAgrupados: any[] = [];
  carregando = true;
  perfilUsuario = '';
  nomeCandidatoLogado = '';

  constructor(
    private resultadoService: ResultadoService,
    private eleicaoService: EleicaoService,
    private authService: AuthService,
    private cd: ChangeDetectorRef
  ) {addIcons({ refreshOutline })}

  ngOnInit() {
    const usuario = this.authService.usuarioLogadoValue;
    if (usuario) {
      this.perfilUsuario = usuario.perfil;
      this.nomeCandidatoLogado = usuario.nome;
    }
  }

  ionViewWillEnter() {
    this.carregarResultados();
  }

carregarResultados(event?: any) {
  if (!event) this.carregando = true;

  this.eleicaoService.listar().subscribe(eleicoes => {
    const eleicoesValidas = eleicoes.filter((e: any) => e.status !== 'AGENDADA');
    
    let todosOsCargos: any[] = [];
    let pendentes = eleicoesValidas.length;

    if (pendentes === 0) {
      this.cargosAgrupados = [];
      this.carregando = false;
      this.cd.detectChanges();
      if (event) event.target.complete();
      return;
    }

    for (const eleicao of eleicoesValidas) {
      this.resultadoService.buscarApuracao(eleicao.id).subscribe({
        next: (apuracao: any) => {
          let cargosComStatus = [];

          if (apuracao && apuracao.cargos && apuracao.cargos.length > 0) {
            cargosComStatus = apuracao.cargos.map((c: any) => {
              let vencedor = null;
              if (c.candidatos && c.candidatos.length > 0 && c.candidatos[0].votos > 0) {
                vencedor = c.candidatos[0];
              }
              return {
                cargo: c.cargo,
                candidatos: c.candidatos || [],
                status: eleicao.status,
                vencedor: vencedor,
                expandido: false,
                data: eleicao.data,  
                turno: eleicao.turno
              };
            });
          } else {
            cargosComStatus.push({
              cargo: 'Sem candidatos cadastrados',
              candidatos: [],
              status: eleicao.status,
              vencedor: null,
              expandido: false,
              data: eleicao.data,   
              turno: eleicao.turno   
            });
          }

          todosOsCargos = [...todosOsCargos, ...cargosComStatus];
          
          pendentes--;
          if (pendentes === 0) this.finalizar(todosOsCargos, event);
        },
        error: (err) => {
          console.error('Erro na apuração', eleicao.id, err);
          pendentes--;
          if (pendentes === 0) this.finalizar(todosOsCargos, event);
        }
      });
    }
  });
}

  finalizar(todosOsCargos: any[], event?: any) {
    console.log('Cargos que chegaram do backend:', todosOsCargos);
    
    if (this.perfilUsuario === 'CANDIDATO') {

      this.cargosAgrupados = todosOsCargos; 
    } else {
      this.cargosAgrupados = todosOsCargos;
    }

    this.carregando = false;
    this.cd.detectChanges();
    if (event) event.target.complete();
  }

  toggleCandidatos(item: any) {
    item.expandido = !item.expandido;
  }
}