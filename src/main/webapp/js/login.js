/* ============================================================
   login.js — Lógica de inicio de sesión
   ============================================================ */
var API = '/api';

function validarFormatoCredenciales(email, password) {
  if (!email) {
    return { ok: false, campo: 'email', mensaje: 'Ingresa tu correo institucional.' };
  }
  if (!password) {
    return { ok: false, campo: 'password', mensaje: 'Ingresa tu contraseña.' };
  }
  if (!/^[^\s@]+@velox\.pe$/i.test(email)) {
    return { ok: false, campo: 'email', mensaje: 'El correo debe tener el formato nombre@velox.pe.' };
  }
  if (password.length < 8 || password.length > 15 ||
      !/[A-Z]/.test(password) || !/[a-z]/.test(password) ||
      !/[0-9]/.test(password) || !/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>/?]/.test(password)) {
    return {
      ok: false,
      campo: 'password',
      mensaje: 'La contraseña debe tener entre 8 y 15 caracteres, con mayúscula, minúscula, número y carácter especial.'
    };
  }
  return { ok: true };
}

/* Reutiliza una sesion solo despues de validarla en el servidor. */
(async function restaurarSesion() {
  var sesion = localStorage.getItem('velox_usuario');
  var token = localStorage.getItem('velox_token');
  if (sesion && token) {
    try {
      var respuesta = await fetch(API + '/auth/session', {
        headers: { 'Authorization': 'Bearer ' + token }
      });
      if (respuesta.ok) {
        var datos = await respuesta.json();
        localStorage.setItem('velox_usuario', JSON.stringify(datos.usuario));
        window.location.href = 'index.jsp';
        return;
      }
    } catch (error) {
      /* El formulario permanece disponible si el servidor no responde. */
    }
  }
  localStorage.removeItem('velox_usuario');
  localStorage.removeItem('velox_token');
})();

window.hacerLogin = async function() {
  var emailInput = document.getElementById('login-email');
  var passwordInput = document.getElementById('login-password');
  var email    = emailInput.value.trim();
  var password = passwordInput.value;
  var errorBox = document.getElementById('login-error');
  var errorText = document.getElementById('login-error-text');
  var btn      = document.getElementById('login-btn');

  function ocultarError() {
    errorBox.classList.remove('visible');
    errorText.textContent = '';
    emailInput.removeAttribute('aria-invalid');
    passwordInput.removeAttribute('aria-invalid');
  }

  function mostrarError(mensaje) {
    errorText.textContent = mensaje;
    errorBox.classList.add('visible');
    errorBox.focus();
  }

  ocultarError();

  var validacion = validarFormatoCredenciales(email, password);
  if (!validacion.ok) {
    mostrarError(validacion.mensaje);
    var campoInvalido = validacion.campo === 'email' ? emailInput : passwordInput;
    campoInvalido.setAttribute('aria-invalid', 'true');
    campoInvalido.focus();
    return;
  }

  btn.disabled = true;
  btn.innerHTML = '<i class="ti ti-loader"></i> Verificando...';

  try {
    var r = await fetch(API + '/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: email, password: password }),
    });
    var data = {};
    try {
      data = await r.json();
    } catch (parseError) {
      data = {};
    }

    if (!data.ok) {
      if (r.status === 401) {
        mostrarError('Usuario o contraseña incorrectos.');
        emailInput.setAttribute('aria-invalid', 'true');
        passwordInput.setAttribute('aria-invalid', 'true');
      } else if (r.status === 429) {
        mostrarError('Demasiados intentos. Espera unos minutos antes de volver a intentar.');
      } else if (r.status >= 500) {
        mostrarError('El servicio de autenticación no está disponible temporalmente.');
      } else {
        mostrarError(data.error || 'No fue posible iniciar sesión. Revisa los datos ingresados.');
      }
      btn.disabled = false;
      btn.innerHTML = '<i class="ti ti-login"></i> Iniciar sesión';
      return;
    }

    /* Guardar sesión localmente */
    localStorage.setItem('velox_usuario', JSON.stringify(data.usuario));
    localStorage.setItem('velox_token', data.token || '');
    window.location.href = 'index.jsp';

  } catch (err) {
    mostrarError('No se pudo conectar con el servidor.');
    btn.disabled = false;
    btn.innerHTML = '<i class="ti ti-login"></i> Iniciar sesión';
  }
};

/* Permitir enviar con Enter */
document.addEventListener('DOMContentLoaded', function() {
  var pass = document.getElementById('login-password');
  if (pass) {
    pass.addEventListener('keydown', function(e) {
      if (e.key === 'Enter') hacerLogin();
    });
  }
});
