import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../../core/auth';

@Component({
  selector: 'app-resumen-compras',
  standalone: true,
  imports: [CommonModule, RouterModule],
  template: `
    <div class="row g-3">
      <div class="col-md-4" *ngIf="esAdmin">
        <a routerLink="../reposicion" class="text-decoration-none">
          <div class="card h-100 shadow-sm border-0 resumen-card">
            <div class="card-body">
              <div class="d-flex align-items-center mb-2"><i class="bi bi-box-seam fs-3 text-primary me-2"></i><h5 class="mb-0">Reposición sugerida</h5></div>
              <p class="text-muted mb-0">Revise productos con stock bajo y genere órdenes de compra.</p>
            </div>
          </div>
        </a>
      </div>
      <div class="col-md-4" *ngIf="esAdmin">
        <a routerLink="../ordenes" class="text-decoration-none">
          <div class="card h-100 shadow-sm border-0 resumen-card">
            <div class="card-body">
              <div class="d-flex align-items-center mb-2"><i class="bi bi-receipt fs-3 text-success me-2"></i><h5 class="mb-0">Órdenes de compra</h5></div>
              <p class="text-muted mb-0">Consulte, envíe, edite o anule órdenes generadas.</p>
            </div>
          </div>
        </a>
      </div>
      <div class="col-md-4">
        <a routerLink="../recepcion" class="text-decoration-none">
          <div class="card h-100 shadow-sm border-0 resumen-card">
            <div class="card-body">
              <div class="d-flex align-items-center mb-2"><i class="bi bi-truck fs-3 text-warning me-2"></i><h5 class="mb-0">Recepción</h5></div>
              <p class="text-muted mb-0">Registre compras y confirme la recepción parcial o total de mercadería.</p>
            </div>
          </div>
        </a>
      </div>
    </div>
  `,
  styles: [`
    .resumen-card { transition: transform .12s ease, box-shadow .12s ease; border-radius: .75rem; }
    .resumen-card:hover { transform: translateY(-2px); box-shadow: 0 .5rem 1rem rgba(0,0,0,.08)!important; }
  `]
})
export class ResumenComprasComponent {
  constructor(public authService: AuthService) {}
  get esAdmin(): boolean { return (this.authService.getRol() || '').toLowerCase() === 'admin'; }
}