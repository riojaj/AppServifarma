-- ============================================================
-- MÓDULO DE CONFIGURACIONES DINÁMICAS (ServiFarma)
-- Tabla key-value para editar, sin reiniciar el servidor, ciertos
-- valores de application.properties desde /configuracion/seguridad.
--
-- Solo el rol ADMIN puede escribir, y siempre con doble verificación:
--   1) contraseña actual del administrador
--   2) código de 6 dígitos enviado por correo (expira en 10 min)
--
-- Claves editables (lista blanca del backend):
--   tiempo_inactividad_minutos, horas_cierre_turno,
--   intentos_fallidos_maximos, bloqueo_minutos,
--   spring.mail.username, spring.mail.password,
--   jsonpe.api-key, cloudinary.cloud-name,
--   cloudinary.api-key, cloudinary.api-secret, jwt.expiration
--
-- NO editables: datasource, jpa, server.port y jwt.secret.
-- ============================================================

CREATE TABLE IF NOT EXISTS system_configurations (
    config_key   VARCHAR(100) NOT NULL COMMENT 'Clave del parámetro (ej. jwt.expiration)',
    config_value TEXT NULL          COMMENT 'Valor del parámetro (secretos cifrados en reposo)',
    description  VARCHAR(200) NULL  COMMENT 'Descripción funcional del parámetro',
    updated_by   VARCHAR(50) NULL   COMMENT 'Usuario administrador del último cambio',
    updated_at   DATETIME NULL      COMMENT 'Fecha/hora del último cambio',
    PRIMARY KEY (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
