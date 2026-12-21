import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AuthService } from '../../auth';
import { AlertaService } from '../../services/alerta';
import { AlertasResumen } from '../../models/alerta.model';
import { TransferenciaService } from '../../services/transferencia';
import { SoundService } from '../../services/sound';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './sidebar.html',
  styleUrls: ['./sidebar.css']
})
export class SidebarComponent implements OnInit, OnDestroy {
  isAdmin: boolean = false;
  puedeDevolver: boolean = false;

  constructor(
    private authService: AuthService,
    private alertaService: AlertaService,
    private transferenciaService: TransferenciaService,
    private soundService: SoundService,
    private router: Router
  ) {}

  get resumen$() {
    return this.alertaService.resumen$;
  }

  get transferenciasPendientes$() {
    return this.transferenciaService.pendientes$;
  }

  ngOnInit(): void {
    const rolRaw = this.authService.getRol() || '';
    this.isAdmin = rolRaw.toUpperCase() === 'ADMIN';
    this.puedeDevolver = this.isAdmin || rolRaw.toUpperCase() === 'VENDEDOR';
    if (this.isAdmin) {
      this.transferenciaService.iniciarSondeo();
    }
  }

  ngOnDestroy(): void {
    this.transferenciaService.detenerSondeo(true);
  }

  claseContador(resumen: AlertasResumen | null): string {
    if (!resumen) {
      return 'nivel-baja';
    }
    const conteo = resumen.nuevaPorSeveridad || {};
    if ((conteo.CRITICA || 0) > 0) return 'nivel-critica';
    if ((conteo.ALTA || 0) > 0) return 'nivel-alta';
    if ((conteo.MEDIA || 0) > 0) return 'nivel-media';
    return 'nivel-baja';
  }

  reproducirClick(): void {
    this.soundService.play('click');
  }

  logout(): void {
    this.soundService.play('click');
    this.authService.logout();
    this.router.navigate(['/login']);
  }
}