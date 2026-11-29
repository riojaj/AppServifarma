import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';

@Component({
  selector: 'app-auditoria-shell',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './auditoria-shell.html',
  styleUrls: ['./auditoria-shell.css']
})
export class AuditoriaShellComponent { }
