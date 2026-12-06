import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class VotoService {
  private apiUrl = environment.apiUrl;
  constructor(private http: HttpClient) {}

  buscarMeusVotos(eleicaoId: number): Observable<string[]> {
  return this.http.get<string[]>(`${this.apiUrl}/eleicoes/${eleicaoId}/votos/meus-votos`);
  }

   registrarVoto(eleicaoId: number, voto: { candidatoId: number }): Observable<any> {
    return this.http.post(`${this.apiUrl}/eleicoes/${eleicaoId}/votos`, voto);
  }
}