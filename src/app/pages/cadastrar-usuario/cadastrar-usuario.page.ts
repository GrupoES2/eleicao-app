import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { CandidatoService, TipoCandidato } from '../../services/candidato';
import { EleicaoService } from '../../services/eleicao';
import { addIcons } from 'ionicons';
import { eyeOutline, eyeOffOutline, trashBinOutline, pencilOutline } from 'ionicons/icons';
import {
  IonContent, IonItem, IonLabel, IonInput, IonSelect, IonSelectOption,
  IonButton, IonSegment, IonSegmentButton, IonList, IonCard, IonCardHeader, IonCardTitle,
  IonHeader, IonToolbar, IonTitle, IonText, IonCardContent, IonIcon, AlertController
} from '@ionic/angular';

@Component({
  selector: 'app-cadastrar-usuario',
  templateUrl: './cadastrar-usuario.page.html',
  styleUrls: ['./cadastrar-usuario.page.scss'],
  standalone: true,
  imports: [
    CommonModule, FormsModule, IonContent, IonItem, IonLabel, IonInput,
    IonSelect, IonSelectOption, IonButton, IonSegment, IonSegmentButton,
    IonList, IonCard, IonCardHeader, IonCardTitle, IonHeader, IonToolbar, IonTitle, IonText,
    IonCardContent, IonIcon
  ]
})
export class CadastrarUsuarioPage implements OnInit {
  tipoCadastro: 'ELEITOR' | 'CANDIDATO' = 'ELEITOR';

  usuariosCadastrados: any[] = [];
  candidatosCadastrados: any[] = [];

  // campos gerais
  nome = '';
  login = '';
  senha = '';
  mensagem = '';
  erro = '';
  tituloEleitor = '';
  mostrarSenha = false;
  
  // campos candidato
  numero: number | null = null;
  cargo: TipoCandidato | '' = '';
  partido = '';
  eleicaoId: number | null = null;

  eleicoes: any[] = [];
  cargos: TipoCandidato[] = ['DEPUTADO_ESTADUAL', 'DEPUTADO_FEDERAL', 'SENADOR', 'GOVERNADOR', 'PRESIDENTE'];

  // controle de edição
  idEditando: string | null = null;        // id do usuário (eleitor)
  candidatoIdEditando: number | null = null; // id do candidato

  constructor(
    private authService: AuthService,
    private candidatoService: CandidatoService,
    private eleicaoService: EleicaoService,
    private cd: ChangeDetectorRef,
    private alertController: AlertController
  ) {
    addIcons({ eyeOutline, eyeOffOutline, trashBinOutline, pencilOutline });
  }

  ngOnInit() {
    this.carregarEleicoes();
    this.carregarListas();
  }

  carregarEleicoes() {
    this.eleicaoService.listar().subscribe({
      next: res => { this.eleicoes = res; this.cd.detectChanges(); },
      error: err => console.error('Erro ao listar eleições', err)
    });
  }

  carregarListas() {
   // busca os dois em paralelo e só junta quando ambos chegarem, evita condição de corrida
  let eleitores: any[] = [];
  let candidatos: any[] = [];
  let pendentes = 2;

  const finalizar = () => {
    pendentes--;
    if (pendentes === 0) {
      this.usuariosCadastrados = [...eleitores, ...candidatos];
      this.cd.detectChanges();
    }
  };

  this.authService.listarUsuarios().subscribe({
    next: (res: any[]) => {
      eleitores = res.map(u => ({ ...u, perfil: 'ELEITOR' }));
      finalizar();
    },
    error: err => { console.error('Erro ao listar eleitores', err); finalizar(); }
  });

  this.candidatoService.listar().subscribe({
    next: (res: any[]) => {
      candidatos = res.map(c => ({ ...c, perfil: 'CANDIDATO' }));
      this.candidatosCadastrados = candidatos;  // <- POPULA AQUI
      finalizar();
    },
    error: err => { console.error('Erro ao listar candidatos', err); finalizar(); }
  });

}

  editarUsuario(usuario: any) {
  console.log('CLICOU:', usuario);
  this.idEditando = null;
  this.candidatoIdEditando = null;
  this.numero = null;
  this.partido = '';
  this.cargo = '';
  this.eleicaoId = null;
  this.tituloEleitor = '';
  this.mostrarSenha = false;

  this.nome = usuario.nome;
  this.login = usuario.login;
  this.senha = '';

  if (usuario.perfil === 'CANDIDATO') {
    const cand = this.candidatosCadastrados.find(c => c.login === usuario.login);
    if (!cand) {
      alert('Candidato não encontrado na lista. Recarregue a página.');
      return;
    }
    this.tipoCadastro = 'CANDIDATO';
    this.candidatoIdEditando = cand.id;
    this.numero = cand.numero;
    this.partido = cand.partido;
    this.cargo = cand.cargo;
    this.eleicaoId = cand.eleicaoId;
  } else {
    this.tipoCadastro = 'ELEITOR';
    this.idEditando = String(usuario.id);
    this.tituloEleitor = usuario.tituloEleitor ?? '';
  }

  this.cd.detectChanges();  
  window.scrollTo(0, 0);
  }

  // ---------- SALVAR ----------
  salvar() {
    if (!this.nome || !this.login) {
      alert('Preencha nome e login.');
      return;
    }

    if (this.tipoCadastro === 'ELEITOR') {
      this.salvarEleitor();
    } else {
      this.salvarCandidato();
    }
  }
  private salvarEleitor() {
  if (!this.senha) {
    alert('Senha é obrigatória.');
    return;
  }

   const titulo = String(this.tituloEleitor ?? '').trim();

  if (!this.tituloEleitor || !/^\d{12}$/.test(this.tituloEleitor)) {
    alert('Título de eleitor deve ter exatamente 12 dígitos numéricos.');
    return;
  }
  const payload = {
    nome: this.nome,
    login: this.login,
    senha: this.senha,
    tituloEleitor: titulo
  };

  if (this.idEditando) {
    this.authService.atualizarUsuario(this.idEditando, payload).subscribe({
      next: () => { alert('Eleitor atualizado!'); this.finalizar(); },
      error: err => this.tratarErro(err, 'Erro ao atualizar eleitor.')
    });
  } else {
    this.authService.cadastrarUsuario(payload).subscribe({
      next: () => { alert('Eleitor cadastrado!'); this.finalizar(); },
      error: err => this.tratarErro(err, 'Erro ao cadastrar eleitor.')
    });
  }
}

  private salvarCandidato() {
    if (!this.numero || !this.partido || !this.cargo || !this.eleicaoId) {
      alert('Preencha número, partido, cargo e eleição.');
      return;
    }
    const payload = {
      nome: this.nome,
      login: this.login,
      senha: this.senha, // vazio no update = mantém
      numero: Number(this.numero),
      partido: this.partido,
      cargo: this.cargo as TipoCandidato,
      eleicaoId: Number(this.eleicaoId)
    };

    if (this.candidatoIdEditando != null) {
      this.candidatoService.alterar(this.candidatoIdEditando, payload).subscribe({
        next: () => { alert('Candidato atualizado!'); this.finalizar(); },
        error: err => this.tratarErro(err, 'Erro ao atualizar candidato.')
      });
    } else {
      if (!this.senha) {
        alert('Senha é obrigatória no cadastro do candidato.');
        return;
      }
      this.candidatoService.cadastrar(payload).subscribe({
        next: () => { alert('Candidato cadastrado!'); this.finalizar(); },
        error: err => this.tratarErro(err, 'Erro ao cadastrar candidato.')
      });
    }
  }

  // ---------- EXCLUIR ----------
  async excluirUsuario(usuario: any) {
    const ehCandidato = usuario.perfil === 'CANDIDATO';
    const alerta = await this.alertController.create({
      header: 'Excluir',
      message: `Deseja excluir ${usuario.nome}?`,
      buttons: [
        { text: 'Cancelar', role: 'cancel' },
        {
          text: 'Excluir',
          role: 'destructive',
          handler: () => {
            if (ehCandidato) {
               this.candidatoService.excluir(usuario.id).subscribe({   
              next: () => { alert('Candidato excluído!'); this.carregarListas(); },
              error: err => {
                if (err.status === 409) alert('Candidato já recebeu votos ou a eleição está encerrada.');
                else if (err.status === 503) alert('Urna indisponível. Tente novamente.');
                else this.tratarErro(err, 'Erro ao excluir candidato.');
                }
              });
            } else {
              this.authService.excluirUsuario(usuario.id).subscribe({
                next: () => { alert('Eleitor excluído!'); this.carregarListas(); },
                error: err => this.tratarErro(err, 'Erro ao excluir eleitor.')
              });
            }
          }
        }
      ]
    });
    await alerta.present();
  }

  // ---------- AUXILIARES ----------
  private finalizar() {
    this.limparFormulario();
    this.carregarListas();
  }

  private tratarErro(err: any, msgPadrao: string) {
    console.error(err);
    if (err.status === 409) alert(err?.error?.message || 'Conflito: dados duplicados ou regra de negócio.');
    else if (err.status === 400) alert(err?.error?.message || 'Dados inválidos.');
    else if (err.status === 401 || err.status === 403) alert('Sem permissão. Faça login como CHEFE.');
    else if (err.status === 503) alert('Urna indisponível.');
    else alert(msgPadrao);
  }

  get estaEditando(): boolean {
  return this.idEditando != null || this.candidatoIdEditando != null;
  }

  limparFormulario() {
    this.idEditando = null;
    this.candidatoIdEditando = null;
    this.nome = ''; this.login = ''; this.senha = '';this.tituloEleitor = '';
    this.numero = null; this.partido = ''; this.cargo = ''; this.eleicaoId = null;
    this.mostrarSenha = false;
  }

  toggleSenha() { this.mostrarSenha = !this.mostrarSenha; }
}