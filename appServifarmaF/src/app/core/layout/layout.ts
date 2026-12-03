import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { SidebarComponent } from './sidebar/sidebar';
import { HeaderComponent } from './header/header';
import { ToastComponent } from './toast/toast';
import { AlertaService } from '../services/alerta';

@Component({
  selector: 'app-layout',
  standalone: true,
  imports: [CommonModule, RouterModule, SidebarComponent, HeaderComponent, ToastComponent],
  templateUrl: './layout.html',
  styleUrls: ['./layout.css']
})
export class LayoutComponent implements OnInit, OnDestroy {
  sidebarOpen = false;

  constructor(private alertaService: AlertaService) {}

  ngOnInit(): void {
    this.alertaService.iniciarSondeo();
  }

  ngOnDestroy(): void {
    this.alertaService.detenerSondeo();
  }

  toggleSidebar(): void {
    this.sidebarOpen = !this.sidebarOpen;
  }
}