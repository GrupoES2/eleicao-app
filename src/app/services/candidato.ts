import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

export type TipoCandidato =
  | 'DEPUTADO_ESTADUAL' | 'DEPUTADO_FEDERAL' | 'SENADOR' | 'GOVERNADOR' | 'PRESIDENTE';

export interface CandidatoResponse {
  id: number;
  nome: string;
  login: string;
  numero: number;
  partido: string;
  cargo: TipoCandidato;
  eleicaoId: number;
}

export interface CandidatoRequest {
  nome: string;
  login: string;
  senha: string;        // vazio no update = mantém
  numero: number;
  partido: string;
  cargo: TipoCandidato;
  eleicaoId: number;
}

@Injectable({ providedIn: 'root' })
export class CandidatoService {
  private apiUrl = environment.apiUrl;
  constructor(private http: HttpClient) {}

  listar(eleicaoId?: number, cargo?: TipoCandidato): Observable<CandidatoResponse[]> {
    let params = new HttpParams();
    if (eleicaoId != null) params = params.set('eleicaoId', eleicaoId);
    if (cargo) params = params.set('cargo', cargo);
    return this.http.get<CandidatoResponse[]>(`${this.apiUrl}/candidatos`, { params });
  }

  buscar(id: number): Observable<CandidatoResponse> {
    return this.http.get<CandidatoResponse>(`${this.apiUrl}/candidatos/${id}`);
  }

  cadastrar(candidato: CandidatoRequest): Observable<CandidatoResponse> {
    return this.http.post<CandidatoResponse>(`${this.apiUrl}/candidatos`, candidato);
  }

  alterar(id: number, candidato: CandidatoRequest): Observable<CandidatoResponse> {
    return this.http.put<CandidatoResponse>(`${this.apiUrl}/candidatos/${id}`, candidato);
  }

  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/candidatos/${id}`);
  }
  atualizarVotos(candidato: any): Observable<any> {
  return this.http.put(`${this.apiUrl}/candidatos/${candidato.id}`, candidato);
}
}