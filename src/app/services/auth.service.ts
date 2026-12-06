import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, map, Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Usuario } from '../models/usuario.model';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private apiUrl = environment.apiUrl;
  private usuarioAtual = new BehaviorSubject<Usuario | null>(null);

  constructor(private http: HttpClient) {
    const salvo = localStorage.getItem('usuario');
    if (salvo) {
      this.usuarioAtual.next(JSON.parse(salvo));
    }
  }

 login(login: string, senha: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/auth/login`, { login, senha }).pipe(
      map(resposta => {
        
        const user = resposta.usuario;
    
        localStorage.setItem('usuario', JSON.stringify(user));
        localStorage.setItem('token', resposta.token); 
        this.usuarioAtual.next(user);
        return user;
      })
    );
  }

  logout() {
    localStorage.removeItem('usuario');
    localStorage.removeItem('token');
    this.usuarioAtual.next(null);
  }

  get usuarioLogado() {
    return this.usuarioAtual.asObservable();
  }
   //para cadastrar usuario no chefe-tabs
    cadastrarUsuario(usuario: any) {
     if (!usuario) throw new Error('usuario é obrigatório');
     return this.http.post(`${this.apiUrl}/eleitores`, usuario);
  }
   get usuarioLogadoValue() {
    return this.usuarioAtual.value;
  }
    listarUsuarios(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/eleitores`);
  }

  excluirUsuario(id: string): Observable<any> {
    return this.http.delete(`${this.apiUrl}/eleitores/${id}`);
  }
    atualizarUsuario(id: string, usuario: any): Observable<any> {
    return this.http.put(`${this.apiUrl}/eleitores/${id}`, usuario);
  }
  atualizarPerfil(dados: { nome: string; login: string; senha: string }): Observable<any> {
  return this.http.put(`${this.apiUrl}/perfil`, dados);
}
  atualizarUsuarioLocal(usuario: Usuario) {
  this.usuarioAtual.next(usuario);
  localStorage.setItem('usuario', JSON.stringify(usuario));
}
}