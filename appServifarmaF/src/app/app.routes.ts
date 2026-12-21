import { Routes } from '@angular/router';
import { LayoutComponent } from './core/layout/layout';
import { LoginComponent } from './features/auth/login/login';
import { DashboardComponent } from './features/dashboard/dashboard/dashboard';
import { AuthGuard } from './core/auth-guard';

export const routes: Routes = [
  // ================================================================
  // RUTA PÚBLICA (LOGIN)
  // ================================================================
  { path: 'login', component: LoginComponent },

  // ================================================================
  // RUTA PRINCIPAL (PROTEGIDA POR AUTHGUARD)
  // ================================================================
  {
    path: '',
    component: LayoutComponent,
    canActivate: [AuthGuard],
    children: [
      // Dashboard (carga directa, sin lazy loading)
      // Compartido: si el rol es admin muestra el panel gerencial (RF38);
      // los demás roles conservan su dashboard operativo actual.
      { path: 'dashboard', component: DashboardComponent },

      // Acceso directo al panel gerencial (RF38): mismo componente del
      // dashboard admin, protegido por rol en la ruta (guard + data).
      {
        path: 'dashboard-gerencial',
        loadComponent: () => import('./features/dashboard/panel-gerencial/panel-gerencial')
          .then(m => m.PanelGerencialComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin'] }
      },

      // ============================================================
      // CATÁLOGOS MAESTROS
      // ============================================================
      {
        path: 'categorias',
        children: [
          { path: '', loadComponent: () => import('./features/categorias/listar/listar').then(m => m.ListarComponent) },
        ]
      },
      // ============================================================
      // GESTIÓN DE COMPRAS (RF18/RF31)
      // ============================================================
      {
        path: 'compras',
        canActivate: [AuthGuard],
        loadComponent: () => import('./features/compras/gestion-compras/gestion-compras')
          .then(m => m.GestionComprasComponent),
        children: [
          { path: '', redirectTo: 'reposicion', pathMatch: 'full' },
          { path: 'resumen', redirectTo: 'reposicion', pathMatch: 'full' },

          {
            path: 'reposicion',
            loadComponent: () => import('./features/compras/reposicion/reposicion')
              .then(m => m.ReposicionComponent),
            canActivate: [AuthGuard],
            data: { roles: ['admin'] }
          },
          {
            path: 'ordenes',
            canActivate: [AuthGuard],
            data: { roles: ['admin'] },
            children: [
              {
                path: '',
                loadComponent: () => import('./features/compras/ordenes-compra/ordenes-compra')
                  .then(m => m.OrdenesCompraComponent)
              },
              {
                path: ':id',
                loadComponent: () => import('./features/compras/orden-compra-detalle/orden-compra-detalle')
                  .then(m => m.OrdenCompraDetalleComponent)
              }
            ]
          },
          {
            path: 'recepcion',
            loadComponent: () => import('./features/compras/registro-compra/registro-compra')
              .then(m => m.RegistroCompraComponent)
          }
        ]
      },
      // Redirecciones de rutas antiguas
      { path: 'reposicion', redirectTo: 'compras/reposicion', pathMatch: 'full' },
      { path: 'ordenes-compra', redirectTo: 'compras/ordenes', pathMatch: 'full' },
      { path: 'ordenes-compra/:id', redirectTo: ({ params }: any) => 'compras/ordenes/' + params['id'] },
      { path: 'registro-compra', redirectTo: 'compras/recepcion', pathMatch: 'full' },
      {
        path: 'fabricantes',
        children: [
          { path: '', loadComponent: () => import('./features/fabricantes/listar/listar').then(m => m.ListarFabricantesComponent) },
        ]
      },
      {
        path: 'proveedores',
        canActivate: [AuthGuard],
        children: [
          {
            path: '',
            loadComponent: () => import('./features/proveedores/listar/listar')
              .then(m => m.ListarProveedoresComponent)
          }

        ]
      },
      {
        path: 'clientes',
        children: [
          { path: '', loadComponent: () => import('./features/clientes/listar/listar').then(m => m.ListarComponent) },
        ]
      },
      {
        path: 'productos',
        children: [
          { path: '', loadComponent: () => import('./features/productos/listar/listar').then(m => m.ListarComponent) },
        ]
      },

      // ============================================================
      // INVENTARIO Y LOTES
      // ============================================================
      {
        path: 'lotes',
        children: [
          { path: '', loadComponent: () => import('./features/lotes/listar/listar').then(m => m.ListarComponent) },
          // Reutiliza el mismo listar con un filtro aplicado (igual que antes en lotes-routing-module.ts)
          { path: 'proximos-a-vencer', loadComponent: () => import('./features/lotes/listar/listar').then(m => m.ListarComponent) }
        ]
      },
      {
        // RF36: gestión de ubicaciones físicas y verificación de stock
        path: 'ubicaciones',
        loadComponent: () => import('./features/ubicaciones/ubicaciones').then(m => m.UbicacionesComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin', 'vendedor'] }
      },
      {
        // RF37: transferencias de stock entre ubicaciones (admin y vendedor)
        path: 'transferencias',
        loadComponent: () => import('./features/transferencias/transferencias').then(m => m.TransferenciasComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin', 'vendedor'] }
      },
      {
        path: 'movimientos-stock',
        loadComponent: () => import('./features/movimientos-stock/listar/listar').then(m => m.ListarComponent)
      },

      // ============================================================
      // VENTAS, CAJA Y TRANSACCIONES
      // ============================================================
      {
        path: 'ventas',
        children: [
          { path: 'listar', loadComponent: () => import('./features/ventas/listar/listar').then(m => m.ListarComponent) },
          { path: '', redirectTo: 'listar', pathMatch: 'full' }
        ]
      },
      {
        // RF32: devoluciones y anulación de ventas (admin y vendedor)
        path: 'devoluciones',
        loadComponent: () => import('./features/devoluciones/gestion-devoluciones/gestion-devoluciones')
          .then(m => m.GestionDevolucionesComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin', 'vendedor'] }
      },
      {
        path: 'demanda',
        children: [
          { path: 'listar', loadComponent: () => import('./features/demanda/listar/listar').then(m => m.ListarComponent) },
          { path: '', redirectTo: 'listar', pathMatch: 'full' }
        ]
      },
      // ============================================================
      // REPORTES, ESTADÍSTICAS Y AUDITORÍA
      // ============================================================
      {
        path: 'reportes',
        loadComponent: () => import('./features/reportes/reportes')
          .then(m => m.ReportesComponent),
        canActivate: [AuthGuard],
        children: [
          {
            path: 'rentabilidad',
            loadComponent: () => import('./features/reportes/rentabilidad/rentabilidad/rentabilidad')
              .then(m => m.RentabilidadComponent)
          },
          {
            path: 'digemit',
            loadComponent: () => import('./features/reportes/digemit/digemit/digemit')
              .then(m => m.DigemitComponent)
          },
          {
            // RF15: reporte de rotación y permanencia (solo administrador)
            path: 'rotacion-permanencia',
            loadComponent: () => import('./features/reportes/rotacion-permanencia/rotacion-permanencia/rotacion-permanencia')
              .then(m => m.RotacionPermanenciaComponent),
            canActivate: [AuthGuard],
            data: { roles: ['admin'] }
          },
          {
            path: 'estadisticas',
            loadComponent: () => import('./features/estadisticas/dashboard/dashboard').then(m => m.DashboardEstadisticasComponent)
          },
          {
            path: '',
            redirectTo: 'rentabilidad',
            pathMatch: 'full'
          }
        ]
      },
      // Ruta antigua: se conserva como redirección para no romper enlaces
      { path: 'estadisticas', redirectTo: 'reportes/estadisticas', pathMatch: 'full' },
      {
        // RF34: módulo unificado de auditoría (solo administrador)
        path: 'auditoria',
        loadComponent: () => import('./features/auditoria/auditoria-shell/auditoria-shell')
          .then(m => m.AuditoriaShellComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin'] },
        children: [
          {
            path: 'registros',
            loadComponent: () => import('./features/auditoria/bitacora/bitacora')
              .then(m => m.BitacoraAuditoriaComponent)
          },
          {
            path: 'resumen',
            loadComponent: () => import('./features/auditoria/resumen/resumen')
              .then(m => m.AuditoriaResumenComponent)
          },
          {
            path: 'comunicaciones',
            loadComponent: () => import('./features/bitacora/listar/listar')
              .then(m => m.ListarComponent)
          },
          { path: '', redirectTo: 'registros', pathMatch: 'full' }
        ]
      },

      // ============================================================
      // CAJA Y USUARIOS (ya estaban bien, sin cambios)
      // ============================================================
      {
        path: 'caja',
        loadComponent: () => import('./features/caja/listar/listar').then(m => m.ListarComponent)
      },
      {
        path: 'usuarios',
        canActivate: [AuthGuard],
        data: { roles: ['admin'] }, // solo administradores
        loadComponent: () => import('./features/usuarios/listar/listar').then(m => m.ListarUsuariosComponent)
      },
      {
        path: 'configuracion/seguridad',
        loadComponent: () => import('./features/configuracion/seguridad/configuracion-seguridad/configuracion-seguridad')
          .then(m => m.ConfiguracionSeguridadComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin', 'vendedor'] }
      },
      {
        path: 'configuracion/correo',
        loadComponent: () => import('./features/configuracion/seguridad/configuracion-seguridad/configuracion-seguridad')
          .then(m => m.ConfiguracionSeguridadComponent),
        canActivate: [AuthGuard],
        data: { roles: ['admin', 'vendedor'] }
      },
      { path: 'configuracion', redirectTo: 'configuracion/seguridad', pathMatch: 'full' },

      // ============================================================
      // REDIRECCIÓN POR DEFECTO
      // ============================================================
      { path: '', redirectTo: '/dashboard', pathMatch: 'full' },
      {
        path: 'alertas',
        loadComponent: () => import('./features/alertas/alertas/alertas').then(m => m.Alertas)
      },

    ]
  },

  // ================================================================
  // RUTA COMODÍN (404)
  // ================================================================
  { path: '**', redirectTo: '/dashboard' }
];