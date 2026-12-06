import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EleicaoService } from '../../services/eleicao';
import { Eleicao } from '../../models/eleicao.model';
import { 
  IonContent, IonCard, IonCardHeader, IonCardTitle, IonCardContent, 
  IonButton, IonSpinner, IonIcon, AlertController, IonList, IonItem, IonLabel, IonInput
  ,IonHeader, IonToolbar, IonTitle,IonBadge, IonFab, IonFabButton
} from '@ionic/angular';
import { addIcons } from 'ionicons';
import { addOutline, trashBinOutline } from 'ionicons/icons';

@Component({
  selector: 'app-gerenciar-eleicao',
  templateUrl: './gerenciar-eleicao.page.html',
  styleUrls: ['./gerenciar-eleicao.page.scss'],
  standalone: true,
  imports: [CommonModule, FormsModule, IonContent, IonCard, IonCardHeader, IonCardTitle,
     IonCardContent, IonButton, IonSpinner, IonIcon, IonHeader,
      IonToolbar, IonTitle,IonButton,IonBadge, IonFab, IonFabButton
    ]
})

export class GerenciarEleicaoPage implements OnInit {
  eleicoes: any[] = [];
  carregando = true;

  constructor(
    private eleicaoService: EleicaoService,
    private cd: ChangeDetectorRef,
    private alertController: AlertController
  ) {}

  ngOnInit() {
    this.carregarStatus();
  }

  carregarStatus() {
    this.carregando = true;
    this.eleicaoService.listar().subscribe({
      next: (lista) => {
        this.eleicoes = lista;
        this.carregando = false;
        this.cd.detectChanges();
      },
      error: (err) => {
        console.error('Erro ao listar eleições:', err);
        this.carregando = false;
        this.cd.detectChanges();
      }
    });
  }

  async criarEleicao() {
    const alerta = await this.alertController.create({
      header: 'Nova Eleição',
      inputs: [
        { name: 'data', type: 'date', placeholder: 'Data' },
        { name: 'turno', type: 'number', placeholder: 'Turno (1 ou 2)' },
        { name: 'abertura', type: 'time', placeholder: 'Abertura' },
        { name: 'encerramento', type: 'time', placeholder: 'Encerramento' }
      ],
      buttons: [
        { text: 'Cancelar', role: 'cancel' },
        {
          text: 'Criar',
          handler: (data) => {
            if (data.data && data.turno && data.abertura && data.encerramento) {
              const novaEleicao = {
                data: data.data, // formato YYYY-MM-DD
                turno: Number(data.turno), // Spring espera Integer
                horarioAbertura: data.abertura + ":00", // Spring espera HH:MM:SS
                horarioEncerramento: data.encerramento + ":00"
              };
              this.eleicaoService.criar(novaEleicao).subscribe({
                next: () => this.carregarStatus(),
                error: (err) => alert('Erro ao criar eleição. Veja o console.')
              });
            } else {
              alert('Preencha todos os campos!');
            }
          }
        }
      ]
    });
    await alerta.present();
  }

  mudarStatus(eleicao: any, novoStatus: string) {
    if (novoStatus === 'ABERTA') {
      this.eleicaoService.abrir(eleicao.id).subscribe({
        next: () => this.carregarStatus(),
        error: (err) => alert('Erro ao abrir votação.')
      });
    } else if (novoStatus === 'ENCERRADA') {
      this.eleicaoService.encerrar(eleicao.id).subscribe({
        next: () => this.carregarStatus(),
        error: (err) => alert('Erro ao encerrar votação.')
      });
    }
  }

   async excluirEleicao(eleicao: any) {
    const alerta = await this.alertController.create({
      header: 'Confirmar Exclusão',
      message: `Deseja realmente excluir a eleição do dia ${eleicao.data}?`,
      buttons: [
        { text: 'Cancelar', role: 'cancel' },
        {
          text: 'Excluir',
          role: 'destructive',
          handler: () => {
            this.eleicaoService.excluir(eleicao.id).subscribe({
              next: () => this.carregarStatus(),
              error: (err) => alert('Erro ao excluir. Não é possível excluir uma eleição que já foi aberta ou encerrada.')
            });
          }
        }
      ]
    });
    await alerta.present();
  }
}