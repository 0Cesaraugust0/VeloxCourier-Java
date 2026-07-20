<!-- Informes: acceso exclusivo para admin, operador y visor. -->
<div class="informes-page">
  <div class="informes-titlebar">
    <div>
      <div class="page-title">Informes</div>
      <div class="page-sub">Informes operativos, ejecutivos, anuales y trazabilidad individual</div>
    </div>
    <div class="informes-actions no-print">
      <button class="btn btn-sm" id="inf-btn-carpeta" onclick="seleccionarCarpetaInformes()" title="Elegir carpeta del repositorio">
        <i class="ti ti-folder"></i> Elegir carpeta
      </button>
      <button class="btn btn-sm" id="inf-btn-imprimir" onclick="imprimirInforme()" disabled>
        <i class="ti ti-printer"></i> Imprimir
      </button>
      <button class="btn btn-primary btn-sm" id="inf-btn-pdf" onclick="crearPdfInforme()" disabled>
        <i class="ti ti-file-type-pdf"></i> Crear PDF
      </button>
    </div>
  </div>

  <div class="informes-folder no-print" id="inf-carpeta-estado">
    <i class="ti ti-folder-open"></i>
    <span>Carpeta del repositorio: <strong id="inf-carpeta-nombre">se elegir&aacute; al guardar</strong></span>
  </div>

  <div class="informes-controles no-print">
    <div class="informes-catalogo">
      <section class="informes-grupo" aria-labelledby="inf-grupo-operativos">
        <div class="informes-grupo-titulo" id="inf-grupo-operativos">
          <span>Informes operativos</span>
          <small>Control, incidencias y trazabilidad</small>
        </div>
        <div class="informes-tipos" role="tablist" aria-label="Informes operativos">
          <button class="informes-tipo is-active" type="button" role="tab" aria-selected="true"
                  data-inf-tipo="ejecutivo" onclick="seleccionarTipoInforme('ejecutivo', this)">
            <i class="ti ti-report"></i>
            <span><strong>Reporte formal</strong><small>Pedidos, estados, pagos e indicadores</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="novedades" onclick="seleccionarTipoInforme('novedades', this)">
            <i class="ti ti-alert-triangle"></i>
            <span><strong>Novedades</strong><small>Hasta 10 casos para seguimiento</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="ficha" onclick="seleccionarTipoInforme('ficha', this)">
            <i class="ti ti-file-search"></i>
            <span><strong>Ficha individual</strong><small>Nombre del destinatario, motorizado o c&oacute;digo</small></span>
          </button>
        </div>
      </section>

      <section class="informes-grupo informes-grupo-ejecutivo" aria-labelledby="inf-grupo-ejecutivos">
        <div class="informes-grupo-titulo" id="inf-grupo-ejecutivos">
          <span>Informes ejecutivos</span>
          <small>Comparaci&oacute;n mensual y trimestral</small>
        </div>
        <div class="informes-tipos" role="tablist" aria-label="Informes ejecutivos">
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="entregas" onclick="seleccionarTipoInforme('entregas', this)">
            <i class="ti ti-chart-line"></i>
            <span><strong>Entregas</strong><small>Volumen, tasa e importes gestionados</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="motorizados" onclick="seleccionarTipoInforme('motorizados', this)">
            <i class="ti ti-users-group"></i>
            <span><strong>Motorizados</strong><small>Dotaci&oacute;n operativa y productividad</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="costos" onclick="seleccionarTipoInforme('costos', this)">
            <i class="ti ti-receipt-2"></i>
            <span><strong>Costos y calidad</strong><small>Incidencias e impacto estimado</small></span>
          </button>
        </div>
      </section>

      <section class="informes-grupo informes-grupo-anual" aria-labelledby="inf-grupo-anual">
        <div class="informes-grupo-titulo" id="inf-grupo-anual">
          <span>Informes anuales</span>
          <small>Ejecutivo y operativos, mes a mes</small>
        </div>
        <div class="informes-tipos" role="tablist" aria-label="Informes anuales">
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="anual" onclick="seleccionarTipoInforme('anual', this)">
            <i class="ti ti-calendar-stats"></i>
            <span><strong>Resumen anual</strong><small>Ejecutivo: acumulado, promedio y extremos</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="tendencias" onclick="seleccionarTipoInforme('tendencias', this)">
            <i class="ti ti-chart-histogram"></i>
            <span><strong>Costos y calidad mensual</strong><small>Operativo: incidencias y variaciones</small></span>
          </button>
          <button class="informes-tipo" type="button" role="tab" aria-selected="false"
                  data-inf-tipo="continuidad" onclick="seleccionarTipoInforme('continuidad', this)">
            <i class="ti ti-user-pause"></i>
            <span><strong>Continuidad operativa</strong><small>Operativo: pausas, inactividad y retorno</small></span>
          </button>
        </div>
      </section>
    </div>

    <div class="informes-filtros" id="inf-filtros-periodo">
      <label>
        <span>Desde</span>
        <input type="date" id="inf-desde" class="filter-select" />
      </label>
      <label>
        <span>Hasta</span>
        <input type="date" id="inf-hasta" class="filter-select" />
      </label>
      <button class="btn btn-sm informes-atajo" type="button" onclick="aplicarMesActual()">
        <i class="ti ti-calendar-event"></i> Mes actual
      </button>
      <span class="informes-limite"><i class="ti ti-info-circle"></i> Periodo diario, semanal, mensual o personalizado</span>
      <button class="btn btn-primary btn-sm informes-emitir" id="inf-btn-generar-periodo" onclick="generarInforme()">
        <i class="ti ti-report-analytics"></i> Emitir informe
      </button>
    </div>

    <div class="informes-filtros" id="inf-filtros-comparativo" hidden>
      <label>
        <span>Mes de an&aacute;lisis</span>
        <input type="month" id="inf-mes-comparacion" class="filter-select" />
      </label>
      <span class="informes-limite"><i class="ti ti-arrows-exchange"></i> Comparaci&oacute;n autom&aacute;tica con el mes y trimestre anteriores</span>
      <button class="btn btn-primary btn-sm informes-emitir" id="inf-btn-generar-comparativo" onclick="generarInforme()">
        <i class="ti ti-chart-bar"></i> Emitir comparativo
      </button>
    </div>

    <div class="informes-filtros informes-filtros-anual" id="inf-filtros-anual" hidden>
      <details class="informes-panel-config" id="inf-panel-config" open>
        <summary>
          <span class="informes-panel-identidad">
            <i class="ti ti-adjustments-horizontal"></i>
            <span><strong id="inf-panel-titulo">Configurar informe anual</strong>
              <small id="inf-panel-resumen">A&ntilde;o 2026 | 3 m&eacute;tricas</small></span>
          </span>
          <span class="informes-panel-desplegar">Filtros y m&eacute;tricas <i class="ti ti-chevron-down"></i></span>
        </summary>

        <div class="informes-panel-cuerpo">
          <div class="informes-panel-campos">
            <label>
              <span>A&ntilde;o de an&aacute;lisis</span>
              <input type="number" id="inf-anio" class="filter-select" min="2020" step="1" />
            </label>
            <label id="inf-umbral-contenedor" hidden>
              <span>Sin actividad desde</span>
              <select id="inf-umbral-dias" class="filter-select">
                <option value="7">7 d&iacute;as</option>
                <option value="15">15 d&iacute;as</option>
                <option value="30" selected>30 d&iacute;as</option>
                <option value="60">60 d&iacute;as</option>
              </select>
            </label>
          </div>

          <fieldset class="informes-selector-metricas">
            <legend>Indicadores para las barras <small id="inf-metricas-contador">3 de 3</small></legend>
            <div class="informes-metricas-checks" id="inf-metricas-checks"></div>
          </fieldset>

          <div class="informes-panel-presentacion">
            <div>
              <span>M&eacute;tricas seleccionadas</span>
              <div class="informes-panel-etiquetas" id="inf-metricas-seleccionadas"></div>
            </div>
            <div>
              <span>Valores que presentar&aacute;</span>
              <div class="informes-panel-etiquetas" id="inf-valores-presentados"></div>
            </div>
          </div>
        </div>
      </details>

      <div class="informes-panel-accion">
        <small>La selecci&oacute;n se aplicar&aacute; a la vista, impresi&oacute;n y PDF.</small>
        <button class="btn btn-primary btn-sm" id="inf-btn-generar-anual" onclick="generarInforme()">
          <i class="ti ti-chart-bar"></i> Emitir an&aacute;lisis
        </button>
      </div>
    </div>

    <div class="informes-filtros informes-filtros-codigo" id="inf-filtros-codigo" hidden>
      <label>
        <span>Apellidos y nombres o c&oacute;digo</span>
        <input type="search" id="inf-codigo-pedido" class="filter-select" maxlength="100"
               placeholder="Ej. Mar&iacute;a P&eacute;rez o C-5957" autocomplete="off" />
      </label>
      <button class="btn btn-primary btn-sm informes-emitir" id="inf-btn-generar-ficha" onclick="generarInforme()">
        <i class="ti ti-search"></i> Buscar pedido
      </button>
    </div>

    <div class="informes-resultados-ficha" id="inf-ficha-resultados" aria-live="polite" hidden></div>
  </div>

  <div id="inf-error" class="informes-error no-print" role="alert"></div>

  <div class="informes-empty no-print" id="inf-empty">
    <i class="ti ti-report" id="inf-empty-icon"></i>
    <strong id="inf-empty-titulo">Emite el reporte formal</strong>
    <span id="inf-empty-texto">Generar&aacute; la estructura del modelo A4 con resumen, conciliaci&oacute;n, indicadores y firmas.</span>
  </div>

  <article class="informe-documento" id="informe-documento" hidden>
    <header class="informe-cabecera">
      <div class="informe-cabecera-identidad">
        <img class="informe-logo" src="img/velox_logo_reporte.png" alt="Velox Courier" />
        <div>
          <div class="informe-marca">VELOX COURIER</div>
          <h1 id="inf-titulo-reporte">Informe</h1>
        </div>
      </div>
      <div class="informe-codigo" id="inf-codigo">-</div>
    </header>

    <section class="informe-identidad">
      <div><span>Alcance</span><strong id="inf-meta-alcance">-</strong></div>
      <div><span>Responsable</span><strong id="inf-meta-emisor">-</strong></div>
      <div><span>Rol</span><strong id="inf-meta-rol">-</strong></div>
      <div><span>&Aacute;rea</span><strong id="inf-meta-area">-</strong></div>
      <div><span>Fecha de emisi&oacute;n</span><strong id="inf-meta-emision">-</strong></div>
      <div><span>Versi&oacute;n</span><strong id="inf-meta-version">-</strong></div>
    </section>

    <div id="inf-contenido-reporte"></div>

    <footer class="informe-pie">
      Documento emitido por Velox Courier. La vista, la impresi&oacute;n y el PDF corresponden al mismo corte de informaci&oacute;n.
    </footer>
  </article>

  <div class="informes-guardados no-print" id="inf-guardados" hidden>
    <div class="card-head"><span class="card-title">PDF guardados en esta sesi&oacute;n</span></div>
    <div id="inf-guardados-lista"></div>
  </div>
</div>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
