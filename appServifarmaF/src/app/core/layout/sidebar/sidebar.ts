import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AuthService } from '../../auth';
import { AlertaService } from '../../services/alerta';
import { AlertasResumen } from '../../models/alerta.model';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './sidebar.html',
  styleUrls: ['./sidebar.css']
})
export class SidebarComponent implements OnInit {
  nombreCompleto: string = '';
  usuario: string = '';
  rol: string = '';
  isAdmin: boolean = false;
  puedeDevolver: boolean = false;

  constructor(
    private authService: AuthService,
    private alertaService: AlertaService,
    private router: Router
  ) {}

  get resumen$() {
    return this.alertaService.resumen$;
  }

  ngOnInit(): void {
    this.usuario = this.authService.getUsuario() || '';
    this.nombreCompleto = this.authService.getNombreCompleto?.() || this.usuario;
    const rolRaw = this.authService.getRol() || '';
    this.rol = rolRaw.charAt(0).toUpperCase() + rolRaw.slice(1).toLowerCase();
    this.isAdmin = rolRaw.toUpperCase() === 'ADMIN';
    this.puedeDevolver = this.isAdmin || rolRaw.toUpperCase() === 'VENDEDOR';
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

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }
}