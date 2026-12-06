import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class EleicaoService {
  private apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  listar(): Observable<any[]> {
    const token = localStorage.getItem('token');
    const headers = { Authorization: `Bearer ${token}` };
    return this.http.get<any[]>(`${this.apiUrl}/eleicoes`, { headers });
  }

  criar(eleicao: any): Observable<any> {
    return this.http.post(`${this.apiUrl}/eleicoes`, eleicao);
  }

 
  abrir(id: string | number): Observable<any> {
    return this.http.post(`${this.apiUrl}/eleicoes/${id}/abertura`, {});
  }

  encerrar(id: string | number): Observable<any> {
    return this.http.post(`${this.apiUrl}/eleicoes/${id}/encerramento`, {});
  }

  excluir(id: string | number): Observable<any> {
    return this.http.delete(`${this.apiUrl}/eleicoes/${id}`);
  }
}