import { Injectable } from '@angular/core';

export type TipoSonido = 'exito' | 'error' | 'advertencia' | 'info' | 'click';

interface Nota {
  frecuencia: number;
  inicio: number;
  duracion: number;
  tipo?: OscillatorType;
  volumen?: number;
}

@Injectable({ providedIn: 'root' })
export class SoundService {
  private readonly storageKey = 'sf_sonidos_activos';
  private contexto: AudioContext | null = null;

  get habilitado(): boolean {
    try {
      return localStorage.getItem(this.storageKey) !== 'false';
    } catch {
      return true;
    }
  }

  setHabilitado(valor: boolean): void {
    try {
      localStorage.setItem(this.storageKey, valor ? 'true' : 'false');
    } catch {
      // Sin almacenamiento disponible: se mantiene el valor por defecto.
    }
  }

  play(tipo: TipoSonido): void {
    if (!this.habilitado) return;

    const notas = this.notasPorTipo(tipo);
    const ctx = this.obtenerContexto();
    if (!ctx) return;

    const iniciar = () => {
      const ahora = ctx.currentTime + 0.01;
      for (const nota of notas) {
        this.reproducirNota(ctx, nota, ahora);
      }
    };

    if (ctx.state === 'suspended') {
      ctx.resume().then(iniciar).catch(() => {});
    } else {
      iniciar();
    }
  }

  private notasPorTipo(tipo: TipoSonido): Nota[] {
    switch (tipo) {
      case 'exito':
        return [
          { frecuencia: 523.25, inicio: 0, duracion: 0.14, tipo: 'sine', volumen: 0.05 },
          { frecuencia: 659.25, inicio: 0.09, duracion: 0.2, tipo: 'sine', volumen: 0.05 }
        ];
      case 'error':
        return [
          { frecuencia: 349.23, inicio: 0, duracion: 0.16, tipo: 'triangle', volumen: 0.045 },
          { frecuencia: 261.63, inicio: 0.12, duracion: 0.22, tipo: 'triangle', volumen: 0.045 }
        ];
      case 'advertencia':
        return [
          { frecuencia: 440, inicio: 0, duracion: 0.1, tipo: 'sine', volumen: 0.045 },
          { frecuencia: 440, inicio: 0.14, duracion: 0.12, tipo: 'sine', volumen: 0.045 }
        ];
      case 'info':
        return [{ frecuencia: 587.33, inicio: 0, duracion: 0.16, tipo: 'sine', volumen: 0.04 }];
      case 'click':
      default:
        return [{ frecuencia: 880, inicio: 0, duracion: 0.05, tipo: 'sine', volumen: 0.02 }];
    }
  }

  private reproducirNota(ctx: AudioContext, nota: Nota, ahora: number): void {
    const osc = ctx.createOscillator();
    const ganancia = ctx.createGain();

    osc.type = nota.tipo ?? 'sine';
    osc.frequency.setValueAtTime(nota.frecuencia, ahora + nota.inicio);

    const inicio = ahora + nota.inicio;
    const fin = inicio + nota.duracion;
    const volumen = nota.volumen ?? 0.04;

    ganancia.gain.setValueAtTime(0.0001, inicio);
    ganancia.gain.exponentialRampToValueAtTime(volumen, inicio + 0.015);
    ganancia.gain.exponentialRampToValueAtTime(0.0001, fin);

    osc.connect(ganancia);
    ganancia.connect(ctx.destination);

    osc.start(inicio);
    osc.stop(fin + 0.03);
    osc.onended = () => {
      osc.disconnect();
      ganancia.disconnect();
    };
  }

  private obtenerContexto(): AudioContext | null {
    if (this.contexto) return this.contexto;
    try {
      const Ctor = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
      if (!Ctor) return null;
      this.contexto = new Ctor();
      return this.contexto;
    } catch {
      return null;
    }
  }
}
