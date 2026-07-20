/* Informes administrativos: admin, operador y visor. */
var _INF_API = '/api/informes';
var _INF_ROLES = ['admin', 'operador', 'visor'];
var _INF_TIPOS = [
  'ejecutivo', 'novedades', 'ficha', 'entregas', 'motorizados', 'costos',
  'anual', 'tendencias', 'continuidad',
];
var _INF_COMPARATIVOS = ['entregas', 'motorizados', 'costos'];
var _INF_ANUALES = ['anual', 'tendencias', 'continuidad'];
var _INF_METRICAS_ANUALES = {
  anual: [
    ['total', 'Pedidos registrados'], ['entregados', 'Entregas completadas'],
    ['tasa_entrega', 'Tasa de entrega'], ['incidencias', 'Operaciones con incidencia'],
    ['tasa_incidencias', 'Tasa de incidencias'], ['monto_gestionado', 'Monto gestionado'],
  ],
  tendencias: [
    ['incidencias', 'Operaciones con incidencia'], ['tasa_incidencias', 'Tasa de incidencias'],
    ['monto_afectado', 'Monto afectado'], ['cancelado', 'Cancelaciones'],
    ['devolucion', 'Devoluciones'], ['cambio', 'Cambios o recambios'],
    ['reprogramado', 'Reprogramaciones'], ['uso_eficiente', 'Uso eficiente'],
  ],
  continuidad: [
    ['con_actividad', 'Con actividad'], ['sin_actividad', 'Sin pedidos en el mes'],
    ['retornos', 'Retornos tras una pausa'],
    ['promedio_dias_sin_actividad', 'Promedio de dias sin actividad'],
  ],
};
var _INF_METRICAS_PREDETERMINADAS = {
  anual: ['entregados', 'tasa_entrega', 'incidencias'],
  tendencias: ['cancelado', 'devolucion', 'monto_afectado'],
  continuidad: ['con_actividad', 'sin_actividad', 'retornos'],
};
var _INF_ESTADOS = {
  entregado: 'Entregado',
  'no-entregado': 'No entregado',
  ausente: 'Ausente',
  cancelado: 'Cancelado',
  cambio: 'Cambio',
  devolucion: 'Devolucion',
  reprogramado: 'Reprogramado',
  proceso: 'En proceso',
  'en-proceso': 'En proceso',
  recojo: 'Recojo',
};
var _infTipo = 'ejecutivo';
var _infReporte = null;
var _infCarpeta = null;
var _infGuardados = [];

function _infSesion() {
  var raw = localStorage.getItem('velox_usuario');
  if (!raw) return null;
  try { return JSON.parse(raw); } catch (error) { return null; }
}

function _infToken() {
  return localStorage.getItem('velox_token') || '';
}

function _infFechaLocal(date) {
  var mm = ('0' + (date.getMonth() + 1)).slice(-2);
  var dd = ('0' + date.getDate()).slice(-2);
  return date.getFullYear() + '-' + mm + '-' + dd;
}

function _infEscape(value) {
  return String(value === null || value === undefined ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}

function _infTexto(value, fallback) {
  return value === null || value === undefined || value === '' ? (fallback || '-') : String(value);
}

function _infMoneda(value) {
  return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(Number(value) || 0);
}

function _infFecha(value) {
  if (!value) return '-';
  var date = new Date(String(value).slice(0, 10) + 'T00:00:00');
  if (Number.isNaN(date.getTime())) return _infTexto(value);
  return new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium' }).format(date);
}

function _infFechaHora(value) {
  if (!value) return '-';
  var normalized = typeof value === 'string' ? value.replace(' ', 'T') : value;
  var date = new Date(normalized);
  if (Number.isNaN(date.getTime())) return _infTexto(value);
  return new Intl.DateTimeFormat('es-PE', {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima',
  }).format(date);
}

function _infDias(desde, hasta) {
  var inicio = Date.parse(desde + 'T00:00:00Z');
  var fin = Date.parse(hasta + 'T00:00:00Z');
  return Math.floor((fin - inicio) / 86400000) + 1;
}

function _infEstado(value) {
  return _INF_ESTADOS[value] || _infTexto(value);
}

function _infRol(value) {
  var roles = { admin: 'Administrador', operador: 'Operador', visor: 'Consulta de oficina' };
  return roles[value] || _infTexto(value);
}

function _infSet(id, value) {
  var element = document.getElementById(id);
  if (element) element.textContent = value;
}

function _infMostrarError(message) {
  var error = document.getElementById('inf-error');
  if (!error) return;
  error.textContent = message || '';
  error.style.display = message ? 'block' : 'none';
}

function _infBotonCargando(id, loading, loadingText) {
  var button = document.getElementById(id);
  if (!button) return;
  if (loading) {
    button.dataset.original = button.innerHTML;
    button.disabled = true;
    button.innerHTML = '<i class="ti ti-loader"></i> ' + loadingText;
  } else {
    if (button.dataset.original) button.innerHTML = button.dataset.original;
    button.disabled = false;
  }
}

async function _infFetch(url, options) {
  var token = _infToken();
  if (!token) {
    localStorage.removeItem('velox_usuario');
    window.location.href = 'login.jsp';
    throw new Error('Vuelve a iniciar sesion para habilitar los informes protegidos.');
  }

  var requestOptions = options || {};
  requestOptions.headers = Object.assign({}, requestOptions.headers || {}, {
    Authorization: 'Bearer ' + token,
  });
  var response = await fetch(url, requestOptions);
  var contentType = response.headers.get('content-type') || '';

  if (!response.ok) {
    var data = contentType.includes('application/json') ? await response.json() : {};
    if (response.status === 401) {
      localStorage.removeItem('velox_token');
      localStorage.removeItem('velox_usuario');
      window.location.href = 'login.jsp';
    }
    throw new Error(data.error || 'No se pudo completar la operacion.');
  }
  return response;
}

function _infEmptyCopy(tipo) {
  var copies = {
    ejecutivo: {
      icono: 'ti ti-report',
      titulo: 'Emite el reporte formal',
      texto: 'Generara el modelo A4 con resumen, estados, conciliacion, indicadores y firmas.',
    },
    novedades: {
      icono: 'ti ti-alert-triangle',
      titulo: 'Consulta las novedades del periodo',
      texto: 'Se mostraran como maximo los 10 casos mas recientes que requieren seguimiento.',
    },
    ficha: {
      icono: 'ti ti-file-search',
      titulo: 'Busca una ficha individual',
      texto: 'Ingresa apellidos y nombres del destinatario, del motorizado o el codigo del pedido.',
    },
    entregas: {
      icono: 'ti ti-chart-line',
      titulo: 'Compara entregas e importes',
      texto: 'El sistema contrastara el mes elegido y su trimestre con los periodos anteriores.',
    },
    motorizados: {
      icono: 'ti ti-users-group',
      titulo: 'Evalua dotacion y productividad',
      texto: 'Se contaran los motorizados que realmente gestionaron pedidos durante cada periodo.',
    },
    costos: {
      icono: 'ti ti-receipt-2',
      titulo: 'Revisa costos y calidad',
      texto: 'Se compararan incidencias, uso eficiente y monto afectado estimado.',
    },
    anual: {
      icono: 'ti ti-calendar-stats',
      titulo: 'Emite el resumen ejecutivo anual',
      texto: 'Los meses del anio elegido mostraran acumulado, maximo, minimo, promedio y variacion mensual.',
    },
    tendencias: {
      icono: 'ti ti-chart-histogram',
      titulo: 'Analiza costos y calidad mes a mes',
      texto: 'Elige hasta tres indicadores operativos para conservar una lectura clara.',
    },
    continuidad: {
      icono: 'ti ti-user-pause',
      titulo: 'Revisa continuidad e inactividad',
      texto: 'El umbral elegido identificara pausas sin confundirlas con una baja definitiva.',
    },
  };
  return copies[tipo];
}

function _infLimpiarReporte() {
  _infReporte = null;
  var documentElement = document.getElementById('informe-documento');
  var empty = document.getElementById('inf-empty');
  if (documentElement) documentElement.hidden = true;
  if (empty) empty.style.display = 'flex';
  var printButton = document.getElementById('inf-btn-imprimir');
  var pdfButton = document.getElementById('inf-btn-pdf');
  if (printButton) printButton.disabled = true;
  if (pdfButton) pdfButton.disabled = true;

  var copy = _infEmptyCopy(_infTipo);
  var icon = document.getElementById('inf-empty-icon');
  if (icon) icon.className = copy.icono;
  _infSet('inf-empty-titulo', copy.titulo);
  _infSet('inf-empty-texto', copy.texto);
}

window.initInformes = async function() {
  var sesion = _infSesion();
  if (!sesion || !_INF_ROLES.includes(sesion.rol)) {
    _infMostrarError('Acceso exclusivo para administracion, operadores y usuarios de consulta de oficina.');
    var controls = document.querySelector('.informes-controles');
    if (controls) controls.style.display = 'none';
    return;
  }

  _infTipo = 'ejecutivo';
  window.aplicarMesActual();
  window.seleccionarTipoInforme('ejecutivo');

  var codeInput = document.getElementById('inf-codigo-pedido');
  if (codeInput) {
    codeInput.addEventListener('keydown', function(event) {
      if (event.key === 'Enter') window.generarInforme();
    });
  }
  var annualYear = document.getElementById('inf-anio');
  if (annualYear) annualYear.addEventListener('input', _infActualizarPanelAnual);
  var inactivityThreshold = document.getElementById('inf-umbral-dias');
  if (inactivityThreshold) inactivityThreshold.addEventListener('change', _infActualizarPanelAnual);

  try {
    await _infFetch(_INF_API + '/catalogos');
  } catch (error) {
    _infMostrarError(error.message);
  }
};

window.aplicarMesActual = function() {
  var hoy = new Date();
  var inicio = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
  var desde = document.getElementById('inf-desde');
  var hasta = document.getElementById('inf-hasta');
  if (desde) desde.value = _infFechaLocal(inicio);
  if (hasta) hasta.value = _infFechaLocal(hoy);
  var mesComparacion = document.getElementById('inf-mes-comparacion');
  if (mesComparacion) mesComparacion.value = _infFechaLocal(hoy).slice(0, 7);
  var anio = document.getElementById('inf-anio');
  if (anio) {
    anio.max = String(hoy.getFullYear());
    anio.value = String(hoy.getFullYear());
  }
};

function _infMetricasAnualesSeleccionadas() {
  return Array.from(document.querySelectorAll('#inf-metricas-checks input:checked'))
    .map(function(input) { return input.value; });
}

function _infActualizarContadorMetricas() {
  var seleccionadas = _infMetricasAnualesSeleccionadas().length;
  _infSet('inf-metricas-contador', seleccionadas + ' de 3');
}

function _infEtiquetaMetricaAnual(codigo) {
  var item = (_INF_METRICAS_ANUALES[_infTipo] || []).find(function(metrica) {
    return metrica[0] === codigo;
  });
  return item ? item[1] : codigo;
}

function _infActualizarPanelAnual() {
  if (!_INF_ANUALES.includes(_infTipo)) return;
  var titulos = {
    anual: 'Configurar resumen ejecutivo anual',
    tendencias: 'Configurar costos y calidad mensual',
    continuidad: 'Configurar continuidad operativa',
  };
  var valores = {
    anual: ['Acumulado anual', 'Valor mensual', 'Variaci\u00f3n mensual', 'M\u00e1ximo', 'M\u00ednimo', 'Promedio'],
    tendencias: ['Valor mensual', 'Variaci\u00f3n mensual', 'Monto afectado', 'M\u00e1ximo', 'M\u00ednimo', 'Promedio'],
    continuidad: ['Actividad mensual', 'D\u00edas sin actividad', 'Retornos', 'Variaci\u00f3n mensual', 'M\u00e1ximo', 'M\u00ednimo', 'Promedio'],
  };
  var seleccionadas = _infMetricasAnualesSeleccionadas();
  var anio = document.getElementById('inf-anio');
  var umbral = document.getElementById('inf-umbral-dias');
  var resumen = 'A\u00f1o ' + (anio && anio.value ? anio.value : '-') + ' | ' + seleccionadas.length + ' m\u00e9tricas';
  if (_infTipo === 'continuidad') resumen += ' | Umbral ' + (umbral ? umbral.value : '30') + ' d\u00edas';
  _infSet('inf-panel-titulo', titulos[_infTipo]);
  _infSet('inf-panel-resumen', resumen);

  var metricsContainer = document.getElementById('inf-metricas-seleccionadas');
  if (metricsContainer) {
    metricsContainer.innerHTML = seleccionadas.length ? seleccionadas.map(function(codigo) {
      return '<span>' + _infEscape(_infEtiquetaMetricaAnual(codigo)) + '</span>';
    }).join('') : '<small>Selecciona al menos una m\u00e9trica.</small>';
  }
  var valuesContainer = document.getElementById('inf-valores-presentados');
  if (valuesContainer) {
    valuesContainer.innerHTML = valores[_infTipo].map(function(valor) {
      return '<span>' + _infEscape(valor) + '</span>';
    }).join('');
  }
}

function _infConfigurarMetricasAnuales(tipo) {
  var container = document.getElementById('inf-metricas-checks');
  if (!container || !_INF_METRICAS_ANUALES[tipo]) return;
  var predeterminadas = _INF_METRICAS_PREDETERMINADAS[tipo] || [];
  container.innerHTML = _INF_METRICAS_ANUALES[tipo].map(function(item) {
    var checked = predeterminadas.includes(item[0]) ? ' checked' : '';
    return '<label class="informes-metrica-check"><input type="checkbox" value="' +
      _infEscape(item[0]) + '" onchange="cambiarMetricaAnual(this)"' + checked + ' />' +
      '<span>' + _infEscape(item[1]) + '</span></label>';
  }).join('');
  _infActualizarContadorMetricas();
  _infActualizarPanelAnual();
}

window.cambiarMetricaAnual = function(input) {
  var seleccionadas = _infMetricasAnualesSeleccionadas();
  if (seleccionadas.length > 3) {
    input.checked = false;
    _infMostrarError('Puedes mostrar como maximo tres indicadores en las barras.');
  } else {
    _infMostrarError('');
  }
  _infActualizarContadorMetricas();
  _infActualizarPanelAnual();
};

window.seleccionarTipoInforme = function(tipo) {
  if (!_INF_TIPOS.includes(tipo)) return;
  _infTipo = tipo;
  document.querySelectorAll('[data-inf-tipo]').forEach(function(button) {
    var active = button.dataset.infTipo === tipo;
    button.classList.toggle('is-active', active);
    button.setAttribute('aria-selected', active ? 'true' : 'false');
  });

  var periodFilters = document.getElementById('inf-filtros-periodo');
  var codeFilters = document.getElementById('inf-filtros-codigo');
  var comparativeFilters = document.getElementById('inf-filtros-comparativo');
  var annualFilters = document.getElementById('inf-filtros-anual');
  var isComparative = _INF_COMPARATIVOS.includes(tipo);
  var isAnnual = _INF_ANUALES.includes(tipo);
  if (periodFilters) periodFilters.hidden = tipo === 'ficha' || isComparative || isAnnual;
  if (codeFilters) codeFilters.hidden = tipo !== 'ficha';
  if (comparativeFilters) comparativeFilters.hidden = !isComparative;
  if (annualFilters) annualFilters.hidden = !isAnnual;
  var threshold = document.getElementById('inf-umbral-contenedor');
  if (threshold) threshold.hidden = tipo !== 'continuidad';
  if (isAnnual) _infConfigurarMetricasAnuales(tipo);
  _infLimpiarResultadosFicha();
  _infMostrarError('');
  _infLimpiarReporte();

  if (tipo === 'ficha') {
    window.setTimeout(function() {
      var codeInput = document.getElementById('inf-codigo-pedido');
      if (codeInput) codeInput.focus();
    }, 0);
  }
};

function _infLimpiarResultadosFicha() {
  var container = document.getElementById('inf-ficha-resultados');
  if (!container) return;
  container.hidden = true;
  container.innerHTML = '';
}

function _infRenderCoincidencias(resultados) {
  var container = document.getElementById('inf-ficha-resultados');
  if (!container) return;
  container.hidden = false;
  container.innerHTML = '<p>Selecciona el pedido correcto entre las coincidencias encontradas:</p>' +
    '<div class="informes-coincidencias">' + resultados.map(function(item) {
      return '<div class="informes-coincidencia"><div>' +
        '<strong>' + _infEscape(_infTexto(item.cliente, 'Sin destinatario')) + ' | ' + _infEscape(item.codigo) + '</strong>' +
        '<span>' + _infEscape(_infFecha(item.fecha)) + ' | ' + _infEscape(item.tienda) + ' | ' +
          _infEscape(_infTexto(item.motorizado, 'Sin motorizado')) + '</span></div>' +
        '<button class="btn btn-sm" type="button" onclick="emitirFichaPedido(' + Number(item.id) + ')">Ver ficha</button>' +
      '</div>';
    }).join('') + '</div>';
}

async function _infSolicitarReporte(filtros) {
  var response = await _infFetch(_INF_API + '/generar', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(filtros),
  });
  _infReporte = await response.json();
  _infRenderReporte(_infReporte);
  if (typeof showNotif === 'function') showNotif('Informe emitido: ' + _infReporte.codigo);
}

window.emitirFichaPedido = async function(pedidoId) {
  _infMostrarError('');
  _infLimpiarResultadosFicha();
  _infBotonCargando('inf-btn-generar-ficha', true, 'Emitiendo...');
  try {
    await _infSolicitarReporte({ tipo: 'ficha', pedido_id: Number(pedidoId) });
  } catch (error) {
    _infMostrarError(error.message);
  } finally {
    _infBotonCargando('inf-btn-generar-ficha', false);
  }
};

window.generarInforme = async function() {
  _infMostrarError('');
  _infLimpiarResultadosFicha();
  var filtros;
  var buttonId;

  if (_infTipo === 'ficha') {
    var criterio = (document.getElementById('inf-codigo-pedido').value || '').trim();
    if (criterio.length < 2 || criterio.length > 100) {
      _infMostrarError('Ingresa al menos dos caracteres del nombre o un codigo de pedido.');
      return;
    }
    buttonId = 'inf-btn-generar-ficha';
    _infBotonCargando(buttonId, true, 'Buscando...');
    try {
      var searchResponse = await _infFetch(_INF_API + '/buscar-pedidos?q=' + encodeURIComponent(criterio));
      var searchData = await searchResponse.json();
      var resultados = searchData.resultados || [];
      if (!resultados.length) {
        _infMostrarError('No se encontraron pedidos con ese nombre o codigo.');
      } else if (resultados.length === 1) {
        await _infSolicitarReporte({ tipo: 'ficha', pedido_id: Number(resultados[0].id) });
      } else {
        _infRenderCoincidencias(resultados);
      }
    } catch (error) {
      _infMostrarError(error.message);
    } finally {
      _infBotonCargando(buttonId, false);
    }
    return;
  } else if (_INF_ANUALES.includes(_infTipo)) {
    var anio = Number(document.getElementById('inf-anio').value);
    var anioActual = new Date().getFullYear();
    var metricasAnuales = _infMetricasAnualesSeleccionadas();
    if (!Number.isInteger(anio) || anio < 2020 || anio > anioActual) {
      _infMostrarError('Selecciona un anio entre 2020 y ' + anioActual + '.');
      return;
    }
    if (!metricasAnuales.length || metricasAnuales.length > 3) {
      _infMostrarError('Selecciona entre uno y tres indicadores para las barras.');
      return;
    }
    filtros = { tipo: _infTipo, anio: anio, metricas: metricasAnuales };
    if (_infTipo === 'continuidad') {
      filtros.umbral_dias = Number(document.getElementById('inf-umbral-dias').value || 30);
    }
    buttonId = 'inf-btn-generar-anual';
  } else if (_INF_COMPARATIVOS.includes(_infTipo)) {
    var mes = document.getElementById('inf-mes-comparacion').value;
    if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(mes)) {
      _infMostrarError('Selecciona el mes que deseas analizar.');
      return;
    }
    filtros = { tipo: _infTipo, mes: mes };
    buttonId = 'inf-btn-generar-comparativo';
  } else {
    var desde = document.getElementById('inf-desde').value;
    var hasta = document.getElementById('inf-hasta').value;
    if (!desde || !hasta) {
      _infMostrarError('Selecciona las dos fechas del periodo.');
      return;
    }
    if (desde > hasta) {
      _infMostrarError('La fecha inicial no puede ser posterior a la fecha final.');
      return;
    }
    filtros = { tipo: _infTipo, desde: desde, hasta: hasta };
    buttonId = 'inf-btn-generar-periodo';
  }

  _infBotonCargando(buttonId, true, 'Emitiendo...');
  try {
    await _infSolicitarReporte(filtros);
  } catch (error) {
    _infMostrarError(error.message);
  } finally {
    _infBotonCargando(buttonId, false);
  }
};

function _infKpis(items) {
  return '<section class="informe-kpis">' + items.map(function(item) {
    return '<div class="informe-kpi">' +
      '<span>' + _infEscape(item.etiqueta) + '</span>' +
      '<strong>' + _infEscape(item.valor) + '</strong>' +
      (item.detalle ? '<small>' + _infEscape(item.detalle) + '</small>' : '') +
    '</div>';
  }).join('') + '</section>';
}

function _infRenderEjecutivo(reporte) {
  var resumen = reporte.resumen;
  var duracionSegundos = Number((Number(reporte.duracion_generacion_ms || 0) / 1000).toFixed(1));
  var estados = (resumen.estados_reporte || []).map(function(item) {
    return '<tr data-categoria="' + _infEscape(item.codigo) + '">' +
      '<td><strong>' + _infEscape(item.etiqueta) + '</strong></td>' +
      '<td class="is-numero">' + item.cantidad + '</td>' +
      '<td class="is-numero">' + Number(item.porcentaje || 0).toFixed(1) + '%</td>' +
      '<td>' + _infEscape(item.interpretacion) + '</td>' +
    '</tr>';
  }).join('');

  var detalle = (reporte.detalle || []).map(function(item) {
    return '<tr>' +
      '<td class="is-numero">' + item.numero + '</td>' +
      '<td><strong>' + _infEscape(item.codigo) + '</strong></td>' +
      '<td>' + _infEscape(_infFecha(item.fecha)) + (item.hora_asignacion ? '<small>' + _infEscape(item.hora_asignacion) + ' h</small>' : '') + '</td>' +
      '<td>' + _infEscape(_infTexto(item.cliente)) + '</td>' +
      '<td>' + _infEscape(_infTexto(item.distrito)) + '</td>' +
      '<td>' + _infEscape(_infTexto(item.motorizado, 'Sin asignar')) + '</td>' +
      '<td><span class="informe-estado" data-estado="' + _infEscape(item.estado) + '">' + _infEscape(_infEstado(item.estado)) + '</span></td>' +
      '<td>' + _infEscape(_infTexto(item.metodo_pago)) + '</td>' +
      '<td class="is-moneda">' + _infMoneda(item.monto) + '</td>' +
      '<td>' + _infEscape(_infTexto(item.observaciones, 'Sin observacion')) + '</td>' +
    '</tr>';
  }).join('');
  if (!detalle) detalle = '<tr><td colspan="10" class="informe-sin-datos">No hay pedidos para mostrar en este periodo.</td></tr>';

  var detalleNota = reporte.total_omitidos > 0
    ? 'Se incluyen los 12 pedidos mas recientes como muestra. Los ' + reporte.total_omitidos + ' restantes permanecen disponibles mediante la ficha por codigo.'
    : 'La muestra contiene todos los pedidos registrados en el periodo.';

  var conciliacion = [
    ['Monto total gestionado', resumen.monto_gestionado],
    ['Cobros en efectivo', resumen.cobrado_efectivo],
    ['Transferencias, Yape o Plin', resumen.cobrado_digital],
    ['Otros medios registrados', resumen.cobrado_otros],
    ['Pendiente de cobro', resumen.por_cobrar],
    ['Devoluciones y anulaciones', resumen.devoluciones_anulaciones],
    ['Monto final a conciliar', resumen.monto_conciliar],
  ];

  var incidencias = (reporte.incidencias || []).map(function(item) {
    return '<tr>' +
      '<td class="is-numero">' + item.numero + '</td>' +
      '<td><strong>' + _infEscape(item.codigo) + '</strong></td>' +
      '<td>' + _infEscape(item.tipo) + '</td>' +
      '<td>' + _infEscape(item.descripcion) + '</td>' +
      '<td>' + _infEscape(_infFecha(item.fecha)) + '</td>' +
      '<td>' + _infEscape(_infTexto(item.motorizado, 'Sin asignar')) + '</td>' +
      '<td>' + _infEscape(item.estado_final) + '</td>' +
    '</tr>';
  }).join('');
  if (!incidencias) incidencias = '<tr><td colspan="7" class="informe-sin-datos">No se registraron incidencias en el periodo.</td></tr>';

  var indicadores = (reporte.indicadores || []).map(function(item) {
    var cumple = String(item.evaluacion).toLowerCase() === 'cumple';
    return '<tr>' +
      '<td><strong>' + _infEscape(item.indicador) + '</strong></td>' +
      '<td>' + _infEscape(item.calculo) + '</td>' +
      '<td class="is-numero"><strong>' + _infEscape(item.resultado) + '</strong></td>' +
      '<td>' + _infEscape(item.meta) + '</td>' +
      '<td><span class="informe-evaluacion ' + (cumple ? 'is-cumple' : 'is-alerta') + '">' + _infEscape(item.evaluacion) + '</span></td>' +
    '</tr>';
  }).join('');

  var analisis = (reporte.analisis || []).map(function(item) {
    return '<li>' + _infEscape(item) + '</li>';
  }).join('');

  return '<section class="informe-seccion informe-resumen-formal">' +
      '<div class="informe-seccion-titulo"><div><span>SECCION 1</span><h2>Resumen ejecutivo del reporte</h2></div><small>Consolidado general</small></div>' +
      '<p>' + _infEscape(reporte.lectura_ejecutiva) + '</p>' +
      '<div class="informe-formal-kpis">' + _infKpis([
        { etiqueta: 'Pedidos registrados', valor: resumen.total, detalle: 'Total del periodo' },
        { etiqueta: 'Pedidos entregados', valor: resumen.entregados, detalle: Number(resumen.porcentaje_entregados || 0).toFixed(1) + '% del total' },
        { etiqueta: 'Pedidos pendientes', valor: resumen.pendientes_actualizacion, detalle: 'Requieren actualizacion' },
        { etiqueta: 'Pedidos con incidencia', valor: resumen.incidencias_operativas, detalle: Number(resumen.porcentaje_incidencias || 0).toFixed(1) + '% del total' },
        { etiqueta: 'Tasa de entrega efectiva', valor: Number(resumen.porcentaje_entregados || 0).toFixed(1) + '%', detalle: 'Entregados / registrados' },
        { etiqueta: 'Monto total gestionado', valor: _infMoneda(resumen.monto_gestionado), detalle: 'Productos y delivery' },
        { etiqueta: 'Monto pendiente', valor: _infMoneda(resumen.por_cobrar), detalle: 'Pendiente de cobro' },
        { etiqueta: 'Tiempo del reporte', valor: duracionSegundos + ' s', detalle: 'Generacion automatica' },
      ]) + '</div>' +
    '</section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SECCION 2</span><h2>Resumen de estados de pedidos</h2></div></div>' +
      '<div class="table-wrap"><table class="informe-tabla informe-tabla-compacta informe-estados-formal"><thead><tr>' +
        '<th>Estado</th><th>Cantidad</th><th>Porcentaje</th><th>Interpretacion operativa</th>' +
      '</tr></thead><tbody>' + estados + '</tbody></table></div>' +
    '</section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SECCION 3</span><h2>Detalle de pedidos gestionados</h2></div><small>Muestra: maximo 12</small></div>' +
      '<div class="table-wrap"><table class="informe-tabla informe-tabla-compacta informe-detalle-formal"><thead><tr>' +
        '<th>Nro.</th><th>Codigo</th><th>Fecha y hora</th><th>Cliente</th><th>Distrito</th><th>Motorizado</th><th>Estado</th><th>Pago</th><th>Monto</th><th>Observacion</th>' +
      '</tr></thead><tbody>' + detalle + '</tbody></table></div>' +
      '<p class="informe-nota"><i class="ti ti-info-circle"></i> ' + _infEscape(detalleNota) + '</p>' +
    '</section>' +
    '<section class="informe-seccion informe-conciliacion"><div class="informe-seccion-titulo"><div><span>SECCION 4</span><h2>Resumen de pagos y conciliacion</h2></div></div>' +
      '<table class="informe-tabla informe-finanzas"><tbody>' + conciliacion.map(function(row, index) {
        return '<tr' + (index === conciliacion.length - 1 ? ' class="is-total"' : '') + '><td>' + _infEscape(row[0]) +
          '</td><td>' + _infMoneda(row[1]) + '</td></tr>';
      }).join('') + '</tbody></table>' +
    '</section>' +
    '<div class="informe-formal-pagina-dos">' +
      '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SECCION 5</span><h2>Incidencias registradas</h2></div><small>Hasta 5 casos recientes</small></div>' +
        '<div class="table-wrap"><table class="informe-tabla informe-tabla-compacta informe-incidencias-formal"><thead><tr>' +
          '<th>Nro.</th><th>Pedido</th><th>Tipo</th><th>Descripcion</th><th>Fecha</th><th>Responsable</th><th>Estado final</th>' +
        '</tr></thead><tbody>' + incidencias + '</tbody></table></div>' +
      '</section>' +
      '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SECCION 6</span><h2>Indicadores de control operativo</h2></div></div>' +
        '<div class="table-wrap"><table class="informe-tabla informe-tabla-compacta informe-indicadores-formal"><thead><tr>' +
          '<th>Indicador</th><th>Calculo</th><th>Resultado</th><th>Meta</th><th>Evaluacion</th>' +
        '</tr></thead><tbody>' + indicadores + '</tbody></table></div>' +
      '</section>' +
      '<section class="informe-seccion informe-analisis"><div class="informe-seccion-titulo"><div><span>SECCION 7</span><h2>Analisis operativo</h2></div></div>' +
        '<ul>' + analisis + '</ul>' +
      '</section>' +
      '<section class="informe-seccion informe-conclusion"><div class="informe-seccion-titulo"><div><span>SECCION 8</span><h2>Conclusion del reporte</h2></div></div>' +
        '<p>' + _infEscape(reporte.conclusion) + '</p>' +
      '</section>' +
      '<section class="informe-seccion informe-firmas"><div class="informe-seccion-titulo"><div><span>SECCION 9</span><h2>Firmas de validacion</h2></div></div>' +
        '<div class="informe-firmas-grid">' +
          '<div><span></span><strong>' + _infEscape(reporte.emisor.nombre) + '</strong><small>Administrador / responsable de emision</small></div>' +
          '<div><span></span><strong>Supervisor de operaciones</strong><small>Validacion operativa</small></div>' +
          '<div><span></span><strong>Responsable de conciliacion</strong><small>Conformidad administrativa</small></div>' +
        '</div>' +
      '</section>' +
    '</div>';
}

function _infRenderNovedades(reporte) {
  var resumen = reporte.resumen;
  var filas = reporte.ordenes.map(function(orden) {
    var momento = _infFecha(orden.fecha) + (orden.hora_asignacion ? '<small>' + _infEscape(orden.hora_asignacion) + ' h</small>' : '');
    return '<tr>' +
      '<td><strong>' + _infEscape(orden.codigo) + '</strong></td>' +
      '<td>' + momento + '</td>' +
      '<td><span class="informe-estado" data-estado="' + _infEscape(orden.estado) + '">' + _infEscape(_infEstado(orden.estado)) + '</span></td>' +
      '<td>' + _infEscape(_infTexto(orden.motorizado, 'Sin asignar')) + '</td>' +
      '<td>' + _infEscape(_infTexto(orden.observaciones, 'Sin observacion registrada')) + '</td>' +
    '</tr>';
  }).join('');
  if (!filas) filas = '<tr><td colspan="5" class="informe-sin-datos">No se registraron novedades en el periodo.</td></tr>';

  var nota = reporte.total_omitidos > 0
    ? 'Se muestran los 10 casos mas recientes. Hay ' + reporte.total_omitidos + ' caso(s) adicional(es); usa la ficha por codigo para revisar uno en detalle.'
    : 'Cada caso puede revisarse de forma individual en la ficha por codigo.';

  return _infKpis([
    { etiqueta: 'Novedades', valor: resumen.total, detalle: 'Casos del periodo' },
    { etiqueta: 'No entregados', valor: resumen.no_entregados, detalle: 'Incluye ausencias' },
    { etiqueta: 'Cancelados', valor: resumen.cancelados, detalle: 'Pedidos anulados' },
    { etiqueta: 'Cambios y devoluciones', valor: resumen.cambios_devoluciones, detalle: 'Operaciones especiales' },
  ]) +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SEGUIMIENTO</span><h2>Casos recientes</h2></div><small>Maximo 10 registros</small></div>' +
      '<div class="table-wrap"><table class="informe-tabla informe-novedades"><thead><tr>' +
        '<th>Pedido</th><th>Fecha y hora</th><th>Estado</th><th>Responsable</th><th>Que ocurrio</th>' +
      '</tr></thead><tbody>' + filas + '</tbody></table></div>' +
      '<p class="informe-nota"><i class="ti ti-info-circle"></i> ' + _infEscape(nota) + '</p>' +
    '</section>';
}

function _infDato(label, value, wide) {
  return '<div class="informe-dato' + (wide ? ' is-wide' : '') + '"><span>' + _infEscape(label) + '</span><strong>' +
    _infEscape(_infTexto(value)) + '</strong></div>';
}

function _infRenderFicha(reporte) {
  var pedido = reporte.ordenes[0];
  var telefonos = [pedido.dest_telefono, pedido.dest_telefono_2].filter(Boolean).join(' / ') || '-';
  var productoEspecial = pedido.producto_especial === true || Number(pedido.producto_especial) === 1 ? 'Si' : 'No';
  var trazabilidad = 'Registrado: ' + _infFechaHora(pedido.creado_en) + ' | Ultima actualizacion: ' + _infFechaHora(pedido.actualizado_en);

  return '<section class="informe-ficha-resumen"><div><span>Pedido</span><strong>' + _infEscape(pedido.codigo) + '</strong></div>' +
      '<span class="informe-estado informe-estado-grande" data-estado="' + _infEscape(pedido.estado) + '">' + _infEscape(_infEstado(pedido.estado)) + '</span></section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>RESPONSABLE Y MOMENTO</span><h2>Gestion de la entrega</h2></div></div>' +
      '<div class="informe-datos-grid">' +
        _infDato('Fecha del pedido', _infFecha(pedido.fecha)) +
        _infDato('Hora de asignacion', pedido.hora_asignacion ? pedido.hora_asignacion + ' h' : '-') +
        _infDato('Motorizado responsable', _infTexto(pedido.motorizado, 'Sin asignar')) +
        _infDato('Estado actual', _infEstado(pedido.estado)) +
      '</div></section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>DESTINO</span><h2>Datos de la entrega</h2></div></div>' +
      '<div class="informe-datos-grid">' +
        _infDato('Destinatario', pedido.cliente) +
        _infDato('Telefonos', telefonos) +
        _infDato('Direccion', pedido.dest_direccion) +
        _infDato('Distrito', pedido.distrito) +
      '</div></section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>ORIGEN Y PAGO</span><h2>Comercio asociado</h2></div></div>' +
      '<div class="informe-datos-grid">' +
        _infDato('Tienda', pedido.tienda) +
        _infDato('RUC', pedido.ruc) +
        _infDato('Origen', pedido.origen) +
        _infDato('Metodo de pago', pedido.metodo_pago) +
        _infDato('Pago Velox', pedido.pago_velox) +
        _infDato('Producto especial', productoEspecial) +
      '</div></section>' +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>IMPORTES</span><h2>Detalle economico del pedido</h2></div></div>' +
      _infKpis([
        { etiqueta: 'Delivery base', valor: _infMoneda(pedido.delivery_base) },
        { etiqueta: 'Adicional', valor: _infMoneda(pedido.monto_adicional) },
        { etiqueta: 'Delivery total', valor: _infMoneda(pedido.delivery_total) },
        { etiqueta: 'Monto cobrado', valor: _infMoneda(pedido.monto_cobrado) },
        { etiqueta: 'Valor producto', valor: _infMoneda(pedido.monto_producto) },
        { etiqueta: 'Pago motorizado', valor: _infMoneda(pedido.pago_moto_total) },
      ]) + '</section>' +
    '<section class="informe-seccion informe-observaciones"><div class="informe-seccion-titulo"><div><span>TRAZABILIDAD</span><h2>Observaciones y registro</h2></div></div>' +
      '<p>' + _infEscape(_infTexto(pedido.observaciones, 'Sin observaciones registradas.')) + '</p>' +
      '<small>' + _infEscape(trazabilidad) + '</small>' +
    '</section>';
}

function _infValorComparativo(valor, formato) {
  if (formato === 'moneda') return _infMoneda(valor);
  if (formato === 'porcentaje') return Number(valor || 0).toFixed(1) + '%';
  if (formato === 'decimal') return Number(valor || 0).toFixed(1);
  return String(Number(valor || 0));
}

function _infValorMetrica(estadistica, metrica) {
  if (metrica.estado) return Number((estadistica.estados || {})[metrica.estado] || 0);
  return Number(estadistica[metrica.campo] || 0);
}

function _infVariacionMetrica(actual, anterior, metrica, variacionServidor) {
  var diferencia = Number((actual - anterior).toFixed(2));
  var puntos = metrica.formato === 'porcentaje';
  var porcentaje = anterior ? ((actual - anterior) / Math.abs(anterior)) * 100 : (actual ? null : 0);
  if (variacionServidor && !metrica.estado) {
    diferencia = Number(variacionServidor.diferencia || 0);
    puntos = variacionServidor.unidad === 'puntos';
    porcentaje = variacionServidor.porcentaje;
  }
  var texto = puntos
    ? (diferencia > 0 ? '+' : '') + diferencia.toFixed(1) + ' pp'
    : porcentaje === null
      ? 'Sin base anterior'
      : (porcentaje > 0 ? '+' : '') + Number(porcentaje || 0).toFixed(1) + '%';
  var favorable = metrica.mejor === 'baja' ? diferencia <= 0 : diferencia >= 0;
  var clase = diferencia === 0 ? 'is-neutral' : favorable ? 'is-favorable' : 'is-alerta';
  return '<span class="informe-variacion ' + clase + '">' + _infEscape(texto) + '</span>';
}

function _infTablaComparativa(etiqueta, titulo, comparacion, metricas) {
  var filas = metricas.map(function(metrica) {
    var actual = _infValorMetrica(comparacion.actual, metrica);
    var anterior = _infValorMetrica(comparacion.anterior, metrica);
    return '<tr><td><strong>' + _infEscape(metrica.etiqueta) + '</strong></td>' +
      '<td class="is-numero">' + _infEscape(_infValorComparativo(actual, metrica.formato)) + '</td>' +
      '<td class="is-numero">' + _infEscape(_infValorComparativo(anterior, metrica.formato)) + '</td>' +
      '<td class="is-numero">' + _infVariacionMetrica(actual, anterior, metrica,
        (comparacion.variaciones || {})[metrica.campo]) + '</td></tr>';
  }).join('');

  return '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>' +
      _infEscape(etiqueta) + '</span><h2>' + _infEscape(titulo) + '</h2></div><small>' +
      _infEscape(comparacion.actual.periodo.etiqueta + ' vs. ' + comparacion.anterior.periodo.etiqueta) + '</small></div>' +
    '<div class="table-wrap"><table class="informe-tabla informe-comparativa"><thead><tr>' +
      '<th>Indicador</th><th>' + _infEscape(comparacion.actual.periodo.etiqueta) + '</th><th>' +
      _infEscape(comparacion.anterior.periodo.etiqueta) + '</th><th>Variacion</th>' +
    '</tr></thead><tbody>' + filas + '</tbody></table></div></section>';
}

function _infLecturaEjecutiva(reporte) {
  return '<section class="informe-resumen-formal"><p>' + _infEscape(reporte.lectura_ejecutiva) + '</p></section>';
}

function _infConclusionEjecutiva(reporte) {
  return '<section class="informe-seccion informe-conclusion"><div class="informe-seccion-titulo"><div>' +
      '<span>CONCLUSION</span><h2>Lectura para la toma de decisiones</h2></div></div>' +
    '<p>' + _infEscape(reporte.conclusion) + '</p></section>';
}

function _infRenderEntregas(reporte) {
  var mensual = reporte.comparaciones.mensual;
  var metricas = [
    { campo: 'total', etiqueta: 'Pedidos registrados', formato: 'numero', mejor: 'sube' },
    { campo: 'entregados', etiqueta: 'Entregas completadas', formato: 'numero', mejor: 'sube' },
    { campo: 'tasa_entrega', etiqueta: 'Tasa de entrega efectiva', formato: 'porcentaje', mejor: 'sube' },
    { campo: 'monto_gestionado', etiqueta: 'Monto gestionado', formato: 'moneda', mejor: 'sube' },
    { campo: 'ingreso_delivery', etiqueta: 'Ingreso de delivery', formato: 'moneda', mejor: 'sube' },
  ];
  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Entregas del mes', valor: mensual.actual.entregados, detalle: mensual.actual.periodo.etiqueta },
    { etiqueta: 'Tasa efectiva', valor: mensual.actual.tasa_entrega.toFixed(1) + '%', detalle: 'Entregados / registrados' },
    { etiqueta: 'Monto gestionado', valor: _infMoneda(mensual.actual.monto_gestionado), detalle: 'Producto y delivery' },
    { etiqueta: 'Ingreso delivery', valor: _infMoneda(mensual.actual.ingreso_delivery), detalle: 'Importe operativo' },
  ]) +
    _infTablaComparativa('COMPARACION MENSUAL', 'Evolucion de entregas', mensual, metricas) +
    _infTablaComparativa('COMPARACION TRIMESTRAL', 'Tendencia acumulada', reporte.comparaciones.trimestral, metricas) +
    _infConclusionEjecutiva(reporte);
}

function _infRenderMotorizados(reporte) {
  var mensual = reporte.comparaciones.mensual;
  var metricas = [
    { campo: 'motorizados_operativos', etiqueta: 'Motorizados operativos', formato: 'numero', mejor: 'sube' },
    { campo: 'total', etiqueta: 'Pedidos asignados', formato: 'numero', mejor: 'sube' },
    { campo: 'entregados', etiqueta: 'Entregas completadas', formato: 'numero', mejor: 'sube' },
    { campo: 'promedio_entregas_motorizado', etiqueta: 'Entregas por motorizado', formato: 'decimal', mejor: 'sube' },
    { campo: 'tasa_entrega', etiqueta: 'Tasa de entrega', formato: 'porcentaje', mejor: 'sube' },
    { campo: 'incidencias', etiqueta: 'Pedidos con incidencia', formato: 'numero', mejor: 'baja' },
  ];
  var ranking = (reporte.ranking_motorizados || []).map(function(item, index) {
    return '<tr><td class="is-numero">' + (index + 1) + '</td><td><strong>' + _infEscape(item.nombre) + '</strong></td>' +
      '<td class="is-numero">' + item.pedidos + '</td><td class="is-numero">' + item.entregados + '</td>' +
      '<td class="is-numero">' + Number(item.tasa_entrega || 0).toFixed(1) + '%</td>' +
      '<td class="is-numero">' + item.incidencias + '</td><td class="is-moneda">' + _infMoneda(item.pago_total) + '</td></tr>';
  }).join('');
  if (!ranking) ranking = '<tr><td colspan="7" class="informe-sin-datos">No hubo motorizados con pedidos asignados en el mes.</td></tr>';

  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Motorizados operativos', valor: mensual.actual.motorizados_operativos, detalle: 'Con pedidos asignados' },
    { etiqueta: 'Entregas por motorizado', valor: mensual.actual.promedio_entregas_motorizado.toFixed(1), detalle: 'Promedio del mes' },
    { etiqueta: 'Entregas completadas', valor: mensual.actual.entregados, detalle: mensual.actual.periodo.etiqueta },
    { etiqueta: 'Incidencias', valor: mensual.actual.incidencias, detalle: mensual.actual.tasa_incidencias.toFixed(1) + '% del total' },
  ]) +
    _infTablaComparativa('COMPARACION MENSUAL', 'Dotacion y productividad', mensual, metricas) +
    _infTablaComparativa('COMPARACION TRIMESTRAL', 'Capacidad operativa acumulada', reporte.comparaciones.trimestral, metricas) +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>DETALLE INDIVIDUAL</span>' +
      '<h2>Productividad por apellidos y nombres</h2></div><small>Hasta 10 motorizados del mes</small></div>' +
      '<div class="table-wrap"><table class="informe-tabla informe-ranking"><thead><tr><th>Nro.</th><th>Motorizado</th>' +
      '<th>Pedidos</th><th>Entregados</th><th>Eficiencia</th><th>Incidencias</th><th>Pago registrado</th>' +
      '</tr></thead><tbody>' + ranking + '</tbody></table></div></section>' +
    _infConclusionEjecutiva(reporte);
}

function _infRenderCostos(reporte) {
  var mensual = reporte.comparaciones.mensual;
  var metricas = [
    { campo: 'incidencias', etiqueta: 'Operaciones con incidencia', formato: 'numero', mejor: 'baja' },
    { campo: 'tasa_incidencias', etiqueta: 'Tasa de incidencias', formato: 'porcentaje', mejor: 'baja' },
    { campo: 'monto_afectado', etiqueta: 'Monto afectado estimado', formato: 'moneda', mejor: 'baja' },
    { campo: 'uso_eficiente', etiqueta: 'Uso eficiente del servicio', formato: 'porcentaje', mejor: 'sube' },
  ];
  var estados = [
    ['no-entregado', 'No entregados'], ['ausente', 'Cliente ausente'], ['cancelado', 'Cancelaciones'],
    ['cambio', 'Cambios o recambios'], ['devolucion', 'Devoluciones'], ['reprogramado', 'Reprogramaciones de ruta'],
  ];
  var desglose = estados.map(function(item) {
    var actual = Number(mensual.actual.estados[item[0]] || 0);
    var anterior = Number(mensual.anterior.estados[item[0]] || 0);
    return '<tr><td><strong>' + _infEscape(item[1]) + '</strong></td><td class="is-numero">' + actual + '</td>' +
      '<td class="is-numero">' + anterior + '</td><td class="is-moneda">' +
      _infMoneda(mensual.actual.montos_estado[item[0]] || 0) + '</td></tr>';
  }).join('');

  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Incidencias del mes', valor: mensual.actual.incidencias, detalle: mensual.actual.tasa_incidencias.toFixed(1) + '% del total' },
    { etiqueta: 'Monto afectado', valor: _infMoneda(mensual.actual.monto_afectado), detalle: 'Estimacion, no costo contable' },
    { etiqueta: 'Uso eficiente', valor: mensual.actual.uso_eficiente.toFixed(1) + '%', detalle: 'Entregas concluidas' },
    { etiqueta: 'Cambios y devoluciones', valor: Number(mensual.actual.estados.cambio || 0) + Number(mensual.actual.estados.devolucion || 0), detalle: 'Casos del mes' },
  ]) +
    _infTablaComparativa('COMPARACION MENSUAL', 'Calidad e impacto economico', mensual, metricas) +
    _infTablaComparativa('COMPARACION TRIMESTRAL', 'Evolucion de costos e incidencias', reporte.comparaciones.trimestral, metricas) +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>DESGLOSE DEL MES</span>' +
      '<h2>Origen de las incidencias</h2></div><small>Monto asociado a los pedidos</small></div>' +
      '<div class="table-wrap"><table class="informe-tabla"><thead><tr><th>Tipo</th><th>Mes analizado</th>' +
      '<th>Mes anterior</th><th>Monto afectado</th></tr></thead><tbody>' + desglose + '</tbody></table></div>' +
      '<p class="informe-nota"><i class="ti ti-info-circle"></i> La perdida de ruta requiere un motivo de incidencia propio; mientras no se registre, solo se muestran reprogramaciones.</p></section>' +
    _infConclusionEjecutiva(reporte);
}

function _infFormatoIndicador(value, formato) {
  if (value === null || value === undefined) return '-';
  if (formato === 'moneda') return _infMoneda(value);
  if (formato === 'porcentaje') return Number(value || 0).toFixed(1) + '%';
  if (formato === 'decimal') return Number(value || 0).toFixed(1);
  return new Intl.NumberFormat('es-PE', { maximumFractionDigits: 0 }).format(Number(value) || 0);
}

function _infVariacionMensual(variacion, metrica) {
  if (!variacion || variacion.sin_base) {
    return '<span class="informe-barra-variacion is-base">Base</span>';
  }
  var diferencia = Number(variacion.diferencia || 0);
  var texto = variacion.unidad === 'puntos'
    ? (diferencia > 0 ? '+' : '') + diferencia.toFixed(1) + ' pp'
    : (Number(variacion.porcentaje || 0) > 0 ? '+' : '') + Number(variacion.porcentaje || 0).toFixed(1) + '%';
  var favorable = metrica.mejor === 'baja' ? diferencia <= 0 : diferencia >= 0;
  var clase = diferencia === 0 ? 'is-neutral' : favorable ? 'is-favorable' : 'is-alerta';
  return '<span class="informe-barra-variacion ' + clase + '">' + _infEscape(texto) + '</span>';
}

function _infGraficoMensual(analisis, metrica, index) {
  var estadistico = analisis.estadisticos[metrica.codigo] || {};
  var maximo = Math.max(Number(estadistico.maximo || 0), 1);
  var barras = (analisis.meses || []).map(function(mes) {
    if (!mes.disponible) {
      return '<div class="informe-barra-columna is-pendiente"><span class="informe-barra-valor">-</span>' +
        '<div class="informe-barra-pista"><span style="--barra-altura:0%"></span></div>' +
        '<strong>' + _infEscape(mes.etiqueta) + '</strong><small>Pendiente</small></div>';
    }
    var valor = Number(mes.valores[metrica.codigo] || 0);
    var altura = valor > 0 ? Math.max((valor / maximo) * 100, 5) : 2;
    return '<div class="informe-barra-columna"><span class="informe-barra-valor">' +
        _infEscape(_infFormatoIndicador(valor, metrica.formato)) + '</span>' +
      '<div class="informe-barra-pista"><span style="--barra-altura:' + altura.toFixed(1) + '%"></span></div>' +
      '<strong>' + _infEscape(mes.etiqueta) + '</strong>' +
      _infVariacionMensual(mes.variaciones[metrica.codigo], metrica) + '</div>';
  }).join('');

  return '<section class="informe-grafico informe-grafico-color-' + (index + 1) + '">' +
    '<div class="informe-grafico-cabecera"><div><span>EVOLUCION MENSUAL</span><h3>' +
      _infEscape(metrica.etiqueta) + '</h3></div><div class="informe-grafico-estadisticos">' +
      '<span>Max. <strong>' + _infEscape(_infFormatoIndicador(estadistico.maximo, metrica.formato)) +
        ' (' + _infEscape(estadistico.mes_maximo) + ')</strong></span>' +
      '<span>Min. <strong>' + _infEscape(_infFormatoIndicador(estadistico.minimo, metrica.formato)) +
        ' (' + _infEscape(estadistico.mes_minimo) + ')</strong></span>' +
      '<span>Prom. <strong>' + _infEscape(_infFormatoIndicador(estadistico.promedio, metrica.formato)) +
        '</strong></span></div></div>' +
    '<div class="informe-barras-meses">' + barras + '</div></section>';
}

function _infTablaEstadisticos(analisis) {
  var filas = analisis.metricas.map(function(metrica) {
    var item = analisis.estadisticos[metrica.codigo] || {};
    return '<tr><td><strong>' + _infEscape(metrica.etiqueta) + '</strong></td>' +
      '<td class="is-numero">' + _infEscape(_infFormatoIndicador(item.maximo, metrica.formato)) +
        '<small>' + _infEscape(item.mes_maximo) + '</small></td>' +
      '<td class="is-numero">' + _infEscape(_infFormatoIndicador(item.minimo, metrica.formato)) +
        '<small>' + _infEscape(item.mes_minimo) + '</small></td>' +
      '<td class="is-numero">' + _infEscape(_infFormatoIndicador(item.promedio, metrica.formato)) + '</td></tr>';
  }).join('');
  return '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>RESUMEN ESTADISTICO</span>' +
    '<h2>Maximo, minimo y promedio mensual</h2></div><small>Meses transcurridos del anio</small></div>' +
    '<div class="table-wrap"><table class="informe-tabla informe-estadisticos"><thead><tr><th>Indicador</th>' +
    '<th>Maximo</th><th>Minimo</th><th>Promedio</th></tr></thead><tbody>' + filas + '</tbody></table></div></section>';
}

function _infNotaAnalisis(analisis) {
  if (!analisis.nota) return '';
  return '<p class="informe-nota"><i class="ti ti-info-circle"></i>' + _infEscape(analisis.nota) + '</p>';
}

function _infRenderAnual(reporte) {
  var analisis = reporte.estrategico;
  var resumen = analisis.resumen_anual;
  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Pedidos del anio', valor: resumen.total, detalle: 'Acumulado al corte' },
    { etiqueta: 'Entregas completadas', valor: resumen.entregados, detalle: resumen.tasa_entrega.toFixed(1) + '% del total' },
    { etiqueta: 'Incidencias', valor: resumen.incidencias, detalle: resumen.tasa_incidencias.toFixed(1) + '% del total' },
    { etiqueta: 'Monto gestionado', valor: _infMoneda(resumen.monto_gestionado), detalle: 'Producto y delivery' },
  ]) + analisis.metricas.map(function(metrica, index) {
    return _infGraficoMensual(analisis, metrica, index);
  }).join('') + _infTablaEstadisticos(analisis) + _infNotaAnalisis(analisis) + _infConclusionEjecutiva(reporte);
}

function _infRenderTendencias(reporte) {
  var analisis = reporte.estrategico;
  var resumen = analisis.resumen_anual;
  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Incidencias acumuladas', valor: resumen.incidencias, detalle: resumen.tasa_incidencias.toFixed(1) + '% del total' },
    { etiqueta: 'Monto afectado', valor: _infMoneda(resumen.monto_afectado), detalle: 'Estimacion operativa' },
    { etiqueta: 'Cancelaciones', valor: Number(resumen.estados.cancelado || 0), detalle: 'Acumulado anual' },
    { etiqueta: 'Cambios y devoluciones', valor: Number(resumen.estados.cambio || 0) + Number(resumen.estados.devolucion || 0), detalle: 'Casos observados' },
  ]) + analisis.metricas.map(function(metrica, index) {
    return _infGraficoMensual(analisis, metrica, index);
  }).join('') + _infTablaEstadisticos(analisis) + _infNotaAnalisis(analisis) + _infConclusionEjecutiva(reporte);
}

function _infRenderContinuidad(reporte) {
  var analisis = reporte.estrategico;
  var resumen = analisis.resumen_continuidad;
  var detalle = (analisis.detalle || []).map(function(item) {
    return '<tr><td><strong>' + _infEscape(item.nombre) + '</strong></td>' +
      '<td>' + _infEscape(_infFecha(item.ultima_actividad)) + '</td>' +
      '<td class="is-numero">' + item.dias_sin_actividad + '</td>' +
      '<td>' + _infEscape(item.estado_observado) + '</td>' +
      '<td>' + (item.ultimo_retorno ? _infEscape(_infFecha(item.ultimo_retorno)) +
        '<small>' + item.pausa_antes_retorno + ' dias de pausa</small>' : '-') + '</td></tr>';
  }).join('');
  if (!detalle) detalle = '<tr><td colspan="5" class="informe-sin-datos">No existen motorizados registrados para el corte.</td></tr>';

  return _infLecturaEjecutiva(reporte) + _infKpis([
    { etiqueta: 'Motorizados registrados', valor: resumen.registrados, detalle: 'Al corte anual' },
    { etiqueta: 'Con actividad en el anio', valor: resumen.con_actividad, detalle: 'Al menos un pedido' },
    { etiqueta: 'Sin actividad observada', valor: resumen.sin_actividad, detalle: analisis.umbral_dias + '+ dias' },
    { etiqueta: 'Retornos registrados', valor: resumen.retornos, detalle: 'Despues de una pausa' },
  ]) + analisis.metricas.map(function(metrica, index) {
    return _infGraficoMensual(analisis, metrica, index);
  }).join('') + _infTablaEstadisticos(analisis) +
    '<section class="informe-seccion"><div class="informe-seccion-titulo"><div><span>SEGUIMIENTO INDIVIDUAL</span>' +
      '<h2>Actividad, pausa y retorno</h2></div><small>Umbral: ' + analisis.umbral_dias + ' dias</small></div>' +
      '<div class="table-wrap"><table class="informe-tabla informe-continuidad"><thead><tr><th>Motorizado</th>' +
      '<th>Ultima actividad</th><th>Dias</th><th>Estado observado</th><th>Ultimo retorno</th></tr></thead><tbody>' +
      detalle + '</tbody></table></div>' + _infNotaAnalisis(analisis) + '</section>' + _infConclusionEjecutiva(reporte);
}

function _infRenderReporte(reporte) {
  var documentElement = document.getElementById('informe-documento');
  var empty = document.getElementById('inf-empty');
  if (documentElement) documentElement.hidden = false;
  if (empty) empty.style.display = 'none';
  document.getElementById('inf-btn-imprimir').disabled = false;
  document.getElementById('inf-btn-pdf').disabled = false;

  _infSet('inf-titulo-reporte', reporte.tipo_label);
  _infSet('inf-codigo', reporte.codigo);
  var alcance = reporte.tipo === 'ficha'
    ? 'Pedido ' + reporte.filtros.codigo
    : _INF_COMPARATIVOS.includes(reporte.tipo)
      ? reporte.periodos.mes_actual.etiqueta + ' | ' + reporte.periodos.trimestre_actual.etiqueta
      : _INF_ANUALES.includes(reporte.tipo)
        ? 'Anio ' + reporte.filtros.anio + ' | corte ' + _infFecha(reporte.estrategico.fecha_corte)
      : _infFecha(reporte.filtros.desde) + ' al ' + _infFecha(reporte.filtros.hasta) + ' (' +
        _infDias(reporte.filtros.desde, reporte.filtros.hasta) + ' dias)';
  _infSet('inf-meta-alcance', alcance);
  _infSet('inf-meta-emisor', reporte.emisor.nombre);
  _infSet('inf-meta-rol', _infRol(reporte.emisor.rol));
  _infSet('inf-meta-area', reporte.area || 'Administracion / Operaciones');
  _infSet('inf-meta-emision', _infFechaHora(reporte.generado_en));
  _infSet('inf-meta-version', reporte.version || 'V 1.0');

  var content = '';
  if (reporte.tipo === 'ejecutivo') content = _infRenderEjecutivo(reporte);
  if (reporte.tipo === 'novedades') content = _infRenderNovedades(reporte);
  if (reporte.tipo === 'ficha') content = _infRenderFicha(reporte);
  if (reporte.tipo === 'entregas') content = _infRenderEntregas(reporte);
  if (reporte.tipo === 'motorizados') content = _infRenderMotorizados(reporte);
  if (reporte.tipo === 'costos') content = _infRenderCostos(reporte);
  if (reporte.tipo === 'anual') content = _infRenderAnual(reporte);
  if (reporte.tipo === 'tendencias') content = _infRenderTendencias(reporte);
  if (reporte.tipo === 'continuidad') content = _infRenderContinuidad(reporte);
  document.getElementById('inf-contenido-reporte').innerHTML = content;
  documentElement.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

window.imprimirInforme = function() {
  if (!_infReporte) return;
  var originalTitle = document.title;
  document.title = _infReporte.nombre_archivo.replace(/\.pdf$/i, '');
  window.print();
  window.setTimeout(function() { document.title = originalTitle; }, 500);
};

window.seleccionarCarpetaInformes = async function() {
  _infMostrarError('');
  if (!window.showDirectoryPicker) {
    _infMostrarError('Este navegador no permite fijar una carpeta. Al crear el PDF podras elegir la ubicacion del archivo.');
    return;
  }
  try {
    _infCarpeta = await window.showDirectoryPicker({ mode: 'readwrite', id: 'velox-reportes' });
    _infSet('inf-carpeta-nombre', _infCarpeta.name);
    if (typeof showNotif === 'function') showNotif('Carpeta de informes seleccionada: ' + _infCarpeta.name);
  } catch (error) {
    if (error.name !== 'AbortError') _infMostrarError('No se pudo abrir la carpeta seleccionada.');
  }
};

async function _infGuardarBlobEnCarpeta(blob, fileName) {
  var permission = await _infCarpeta.queryPermission({ mode: 'readwrite' });
  if (permission !== 'granted') permission = await _infCarpeta.requestPermission({ mode: 'readwrite' });
  if (permission !== 'granted') throw new Error('No se concedio permiso para escribir en la carpeta.');

  var fileHandle = await _infCarpeta.getFileHandle(fileName, { create: true });
  var writable = await fileHandle.createWritable();
  await writable.write(blob);
  await writable.close();
  return _infCarpeta.name;
}

async function _infGuardarBlobConSelector(blob, fileName, fileHandle) {
  if (fileHandle) {
    var writable = await fileHandle.createWritable();
    await writable.write(blob);
    await writable.close();
    return 'Ubicacion elegida';
  }

  var url = URL.createObjectURL(blob);
  var link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  window.setTimeout(function() { URL.revokeObjectURL(url); }, 1000);
  return 'Descargas';
}

window.crearPdfInforme = async function() {
  if (!_infReporte) return;
  _infMostrarError('');

  var fileHandle = null;
  try {
    if (!_infCarpeta && window.showSaveFilePicker) {
      fileHandle = await window.showSaveFilePicker({
        id: 'velox-informe-pdf',
        suggestedName: _infReporte.nombre_archivo,
        types: [{ description: 'Documento PDF', accept: { 'application/pdf': ['.pdf'] } }],
      });
    }

    _infBotonCargando('inf-btn-pdf', true, 'Creando PDF...');
    var response = await _infFetch(_INF_API + '/' + encodeURIComponent(_infReporte.id_reporte) + '/pdf');
    var blob = await response.blob();
    var location = _infCarpeta
      ? await _infGuardarBlobEnCarpeta(blob, _infReporte.nombre_archivo)
      : await _infGuardarBlobConSelector(blob, _infReporte.nombre_archivo, fileHandle);

    _infGuardados.unshift({
      nombre: _infReporte.nombre_archivo,
      carpeta: location,
      fecha: new Date(),
    });
    _infRenderGuardados();
    if (typeof showNotif === 'function') showNotif('PDF guardado: ' + _infReporte.nombre_archivo);
  } catch (error) {
    if (error.name !== 'AbortError') _infMostrarError(error.message || 'No se pudo crear el PDF.');
  } finally {
    _infBotonCargando('inf-btn-pdf', false);
  }
};

function _infRenderGuardados() {
  var container = document.getElementById('inf-guardados');
  var list = document.getElementById('inf-guardados-lista');
  if (!container || !list) return;
  container.hidden = !_infGuardados.length;
  list.innerHTML = _infGuardados.map(function(item) {
    return '<div class="informe-guardado-item"><strong>' + _infEscape(item.nombre) + '</strong>' +
      '<span>' + _infEscape(item.carpeta) + ' | ' + _infFechaHora(item.fecha) + '</span></div>';
  }).join('');
}
