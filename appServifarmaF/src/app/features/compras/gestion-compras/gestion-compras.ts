import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../../core/auth';

@Component({
  selector: 'app-gestion-compras',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './gestion-compras.html',
  styleUrls: ['./gestion-compras.css']
})
export class GestionComprasComponent {
  constructor(public authService: AuthService) {}

  get esAdmin(): boolean {
    return (this.authService.getRol() || '').toLowerCase() === 'admin';
  }
}