import { Component, OnInit } from '@angular/core';
import { RouterOutlet, Router } from '@angular/router';
import Swal from 'sweetalert2';
import { AuthService } from './core/auth';
import { SoundService } from './core/services/sound';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet],
  templateUrl: './app.html',
  styleUrls: ['./app.css']
})
export class AppComponent implements OnInit {
  title = 'appServifarmaF';

  constructor(
    private authService: AuthService,
    private router: Router,
    private soundService: SoundService
  ) { }

  ngOnInit(): void {
    this.instalarSonidosSwal();
    const token = this.authService.getToken();
    if (!token) {
      this.router.navigate(['/login']);
    }
  }

  private instalarSonidosSwal(): void {
    const swalRef = Swal as unknown as {
      fire: (...args: any[]) => any;
      __sfSonidosInstalados?: boolean;
    };
    if (swalRef.__sfSonidosInstalados) return;

    const original = swalRef.fire.bind(Swal);
    const soundService = this.soundService;

    swalRef.fire = (...args: any[]) => {
      const primero = args[0];
      const icono = typeof primero === 'string' ? args[2] : primero?.icon;
      if (icono === 'success') soundService.play('exito');
      else if (icono === 'error') soundService.play('error');
      else if (icono === 'warning') soundService.play('advertencia');
      else if (icono === 'info' || icono === 'question') soundService.play('info');
      return original(...args);
    };

    swalRef.__sfSonidosInstalados = true;
  }
}