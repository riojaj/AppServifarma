import {
  Component,
  ElementRef,
  EventEmitter,
  forwardRef,
  HostListener,
  Input,
  OnChanges,
  Output,
  SimpleChanges
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

@Component({
  selector: 'app-searchable-select',
  standalone: true,
  imports: [CommonModule],
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => SearchableSelectComponent),
      multi: true
    }
  ],
  templateUrl: './searchable-select.html',
  styleUrls: ['./searchable-select.css']
})
export class SearchableSelectComponent implements ControlValueAccessor, OnChanges {
  @Input() items: any[] = [];
  @Input() labelKey: string | null = 'nombre';
  @Input() valueKey: string | null = 'id';
  @Input() subLabelKey: string | null = null;
  @Input() extraLabelKey: string | null = null;
  @Input() placeholder = 'Escriba para buscar...';
  @Input() emptyMessage = 'Sin resultados para esa búsqueda.';
  @Input() allowEmpty = false;
  @Input() emptyLabel = 'Todos';
  @Input() invalid = false;
  @Input() small = false;
  @Input() disabled = false;

  @Output() change = new EventEmitter<any>();

  texto = '';
  abierto = false;
  filtro = '';
  resaltado = 0;
  private valor: any = null;

  private onChange: (value: any) => void = () => {};
  private onTouched: () => void = () => {};

  constructor(private el: ElementRef<HTMLElement>) {}

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['items'] && !this.abierto) {
      this.texto = this.etiquetaDeValor(this.valor);
    }
  }

  writeValue(value: any): void {
    this.valor = value;
    this.texto = this.etiquetaDeValor(value);
  }

  registerOnChange(fn: (value: any) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }

  get filtrados(): any[] {
    const q = this.normalizar(this.filtro);
    if (!q) return this.items;
    return this.items.filter(item => {
      const texto = `${this.etiqueta(item)} ${this.subEtiqueta(item)} ${this.etiquetaExtra(item)}`;
      return this.normalizar(texto).includes(q);
    });
  }

  etiqueta(item: any): string {
    if (item === null || item === undefined) return '';
    if (typeof item === 'string' || typeof item === 'number') return String(item);
    if (!this.labelKey) return String(item);
    return String(item[this.labelKey] ?? '');
  }

  subEtiqueta(item: any): string {
    if (!item || typeof item !== 'object' || !this.subLabelKey) return '';
    return String(item[this.subLabelKey] ?? '');
  }

  etiquetaExtra(item: any): string {
    if (!item || typeof item !== 'object' || !this.extraLabelKey) return '';
    return String(item[this.extraLabelKey] ?? '');
  }

  valorDe(item: any): any {
    if (item === null || item === undefined) return null;
    if (typeof item === 'string' || typeof item === 'number') return item;
    if (!this.valueKey) return item;
    return item[this.valueKey];
  }

  etiquetaDeValor(valor: any): string {
    if (valor === null || valor === undefined || valor === '') return '';
    if (this.allowEmpty && (valor === 0 || valor === '0')) return '';
    const encontrado = this.items.find(item => this.valorDe(item) === valor);
    if (encontrado !== undefined) return this.etiqueta(encontrado);
    return String(valor);
  }

  alEnfocar(evento: FocusEvent): void {
    if (this.disabled) return;
    this.abierto = true;
    this.filtro = '';
    this.resaltado = 0;
    const input = evento.target as HTMLInputElement;
    setTimeout(() => input.select());
  }

  alEscribir(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    this.texto = input.value;
    this.filtro = input.value;
    this.resaltado = 0;
    this.abierto = true;
  }

  alDesenfocar(): void {
    setTimeout(() => {
      this.abierto = false;
      this.filtro = '';
      this.texto = this.etiquetaDeValor(this.valor);
      this.onTouched();
    }, 120);
  }

  seleccionar(item: any): void {
    const nuevo = this.valorDe(item);
    this.valor = nuevo;
    this.texto = this.etiqueta(item);
    this.filtro = '';
    this.abierto = false;
    this.onChange(nuevo);
    this.onTouched();
    this.change.emit(nuevo);
  }

  seleccionarVacio(): void {
    this.valor = null;
    this.texto = '';
    this.filtro = '';
    this.abierto = false;
    this.onChange(null);
    this.onTouched();
    this.change.emit(null);
  }

  alTeclar(evento: KeyboardEvent): void {
    if (!this.abierto) {
      if (evento.key === 'ArrowDown' || evento.key === 'Enter') {
        this.abierto = true;
        this.filtro = '';
        this.resaltado = 0;
        evento.preventDefault();
      }
      return;
    }
    const opciones = this.filtrados;
    switch (evento.key) {
      case 'ArrowDown':
        evento.preventDefault();
        if (opciones.length) this.resaltado = (this.resaltado + 1) % opciones.length;
        break;
      case 'ArrowUp':
        evento.preventDefault();
        if (opciones.length) this.resaltado = (this.resaltado - 1 + opciones.length) % opciones.length;
        break;
      case 'Enter':
        evento.preventDefault();
        if (opciones.length && opciones[this.resaltado]) this.seleccionar(opciones[this.resaltado]);
        break;
      case 'Escape':
      case 'Tab':
        this.abierto = false;
        this.filtro = '';
        this.texto = this.etiquetaDeValor(this.valor);
        break;
    }
  }

  @HostListener('document:click', ['$event'])
  alClicDocumento(evento: Event): void {
    if (!this.abierto) return;
    if (!this.el.nativeElement.contains(evento.target as Node)) {
      this.abierto = false;
      this.filtro = '';
      this.texto = this.etiquetaDeValor(this.valor);
    }
  }

  private normalizar(texto: string): string {
    return String(texto ?? '')
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .trim();
  }
}
