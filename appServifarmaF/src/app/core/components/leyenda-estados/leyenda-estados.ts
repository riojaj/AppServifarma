import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';

export interface LeyendaItem {
  etiqueta: string;
  color: string;
  fondo: string;
  descripcion?: string;
}

export interface TonoEstado {
  color: string;
  fondo: string;
}

/** Paleta única de estados del sistema: significado -> color. */
export const TONOS_ESTADO = {
  exito: { color: '#166534', fondo: '#dcfce7' },
  info: { color: '#1d4ed8', fondo: '#dbeafe' },
  alerta: { color: '#92400e', fondo: '#fef3c7' },
  peligro: { color: '#991b1b', fondo: '#fee2e2' },
  neutro: { color: '#475569', fondo: '#f1f5f9' },
  violeta: { color: '#5b21b6', fondo: '#ede9fe' },
  cyan: { color: '#155e75', fondo: '#cffafe' },
  naranja: { color: '#9a3412', fondo: '#ffedd5' },
  amarillo: { color: '#854d0e', fondo: '#fef9c3' }
} as const;

export type TonoEstadoNombre = keyof typeof TONOS_ESTADO;

export function crearLeyenda(
  etiqueta: string,
  tono: TonoEstadoNombre,
  descripcion?: string
): LeyendaItem {
  return { etiqueta, ...TONOS_ESTADO[tono], descripcion };
}

@Component({
  selector: 'app-leyenda-estados',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './leyenda-estados.html',
  styleUrls: ['./leyenda-estados.css']
})
export class LeyendaEstadosComponent {
  @Input({ required: true }) items!: LeyendaItem[];
  @Input() titulo = 'Leyenda';
}
