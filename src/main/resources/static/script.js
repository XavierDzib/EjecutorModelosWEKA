// Configuración de la URL base del Backend en Spring Boot
const API_BASE_URL = '/api/modelo';

// Referencias a los elementos del DOM de index.html
const formCargarModelo = document.getElementById('form-cargar-modelo');
const archivoModelInput = document.getElementById('archivo-model');
const mensajeEstado = document.getElementById('mensaje-estado');

const seccionFormulario = document.getElementById('seccion-formulario');
const formPrediccion = document.getElementById('form-prediccion');
const contenedorCampos = document.getElementById('contenedor-campos');

const seccionResultado = document.getElementById('seccion-resultado');
const textoResultado = document.getElementById('texto-resultado');
const detalleResultado = document.getElementById('detalle-resultado');

/**
 * EVENTO 1: Envío del archivo .model al Backend (/cargar)
 */
formCargarModelo.addEventListener('submit', async (e) => {
    e.preventDefault(); // Evita que la página se recargue

    const file = archivoModelInput.files[0];
    if (!file) return;

    // Preparar el archivo en un contenedor binario multiparte de red
    const formData = new FormData();
    formData.append('file', file);

    mensajeEstado.textContent = "Procesando archivo .model y extrayendo metadatos...";
    mensajeEstado.style.color = "orange";

    // Ocultar secciones previas en caso de que ya existiera otro modelo en memoria
    seccionFormulario.style.display = 'none';
    seccionResultado.style.display = 'none';

    try {
        const response = await fetch(`${API_BASE_URL}/cargar`, {
            method: 'POST',
            body: formData
        });

        if (!response.ok) {
            throw new Error(`Error en el servidor: ${response.statusText}`);
        }

        // Recibir la lista de AttributeDTO (JSON) devuelta por MetadataTransformer
        const metadatosAtributos = await response.json();
        
        mensajeEstado.textContent = "¡Modelo cargado exitosamente en la memoria RAM!";
        mensajeEstado.style.color = "green";

        // Invocar la función encargada de construir el formulario con los metadatos recibidos
        renderizarFormularioDinamico(metadatosAtributos);

    } catch (error) {
        console.error(error);
        mensajeEstado.textContent = `Error al cargar el modelo: ${error.message}`;
        mensajeEstado.style.color = "red";
    }
});

/**
 * FUNCIÓN: Renderiza dinámicamente los campos basados en la lista de AttributeDTO
 * @param {Array} atributos 
 */
function renderizarFormularioDinamico(atributos) {
    // Limpiar campos de cualquier modelo previo que haya estado cargado en el contenedor
    contenedorCampos.innerHTML = '';

    if (atributos.length === 0) {
        contenedorCampos.innerHTML = '<p>El modelo no requiere variables de entrada.</p>';
        return;
    }

    // Recorrer iterativamente cada atributo devuelto por el Backend (omitiendo la clase predictora)
    atributos.forEach(attr => {
        // Crear un contenedor de grupo para cada campo individual
        const grupoDiv = document.createElement('div');
        grupoDiv.style.marginBottom = '15px';

        // Crear etiqueta <label> con el nombre original del atributo en WEKA
        const label = document.createElement('label');
        label.textContent = `${attr.name}: `;
        label.setAttribute('for', attr.name);
        grupoDiv.appendChild(label);

        // Bifurcar la creación del elemento HTML según el tipo de dato web estandarizado
        if (attr.type === 'numeric') {
            // Requerimiento Numérico: campo de texto para que el navegador no borre la coma ("5,1" -> "51");
            // la validación la hace validarCampos() antes de enviar
            const inputNumeric = crearCampoTexto(attr.name, 'Ej. 5.1');
            inputNumeric.inputMode = 'decimal'; // En celulares muestra el teclado numérico
            inputNumeric.dataset.tipo = 'numeric';
            grupoDiv.appendChild(inputNumeric);

        } else if (attr.type === 'date') {
            // Fecha: se escribe como texto con el formato que espera el modelo
            grupoDiv.appendChild(crearCampoTexto(attr.name, `Formato: ${attr.format}`));

        } else if (attr.type === 'text') {
            // Texto libre (atributos string del modelo)
            grupoDiv.appendChild(crearCampoTexto(attr.name, 'Escribe el texto'));

        } else if (attr.type === 'nominal') {
            // Requerimiento Categórico/Nominal: Generar un elemento de selección <select>
            const selectNominal = document.createElement('select');
            selectNominal.id = attr.name;
            selectNominal.name = attr.name;
            selectNominal.required = true;

            // Opción por defecto informativa deshabilitada
            const opcionPorDefecto = document.createElement('option');
            opcionPorDefecto.value = '';
            opcionPorDefecto.textContent = '-- Seleccione una opción --';
            selectNominal.appendChild(opcionPorDefecto);

            // Mapear e inyectar todas las categorías/opciones válidas que acepta el modelo
            attr.options.forEach(opcion => {
                const optionElement = document.createElement('option');
                optionElement.value = opcion;
                optionElement.textContent = opcion;
                selectNominal.appendChild(optionElement);
            });

            grupoDiv.appendChild(selectNominal);
        }

        // Incorporar el bloque estructurado al contenedor principal en pantalla
        contenedorCampos.appendChild(grupoDiv);
    });

    // Hacer visible la sección del formulario adaptado
    seccionFormulario.style.removeProperty ? seccionFormulario.style.removeProperty('display') : seccionFormulario.style.display = 'block';
}

/**
 * FUNCIÓN: Crea un <input type="text"> obligatorio con su texto de ayuda
 * @param {string} nombre Nombre del atributo en WEKA
 * @param {string} ayuda Texto gris que se ve dentro del campo vacío
 */
function crearCampoTexto(nombre, ayuda) {
    const input = document.createElement('input');
    input.type = 'text';
    input.id = nombre;
    input.name = nombre;
    input.placeholder = ayuda;
    input.required = true; // Validación nativa para evitar nulos
    return input;
}

/**
 * FUNCIÓN: Cambia la coma decimal por punto si es la única coma y no hay punto ("5,1" -> "5.1")
 * @param {string} valor Texto escrito por el usuario
 */
function normalizarDecimal(valor) {
    const texto = valor.trim();
    const unaSolaComa = texto.indexOf(',') !== -1 && texto.indexOf(',') === texto.lastIndexOf(',');
    return (unaSolaComa && !texto.includes('.')) ? texto.replace(',', '.') : texto;
}

/**
 * FUNCIÓN: Indica si un texto es un número válido (acepta "5.1", "5,1", "-2", "1e3")
 * @param {string} valor Texto ya normalizado
 */
function esNumeroValido(valor) {
    return valor !== '' && Number.isFinite(Number(valor));
}

/**
 * FUNCIÓN: Revisa los campos numéricos, corrige la coma decimal y marca los que tengan error
 * @returns {boolean} true si todos los campos son válidos
 */
function validarCampos() {
    limpiarErrores();
    let todoValido = true;

    contenedorCampos.querySelectorAll('input[data-tipo="numeric"]').forEach(input => {
        const valor = normalizarDecimal(input.value);
        if (esNumeroValido(valor)) {
            input.value = valor; // Se envía ya con punto decimal
        } else {
            mostrarErrorCampo(input, `El campo ${input.name} debe ser un número, por ejemplo 5.1`);
            todoValido = false;
        }
    });

    return todoValido;
}

/**
 * FUNCIÓN: Muestra un mensaje de error en rojo debajo del campo indicado
 * @param {HTMLElement} input Campo con el problema
 * @param {string} mensaje Texto que verá el usuario
 */
function mostrarErrorCampo(input, mensaje) {
    const error = document.createElement('small');
    error.className = 'error-campo';
    error.textContent = mensaje;
    input.classList.add('campo-invalido');
    input.parentElement.appendChild(error);
}

/**
 * FUNCIÓN: Quita todos los mensajes de error que se mostraron antes
 */
function limpiarErrores() {
    contenedorCampos.querySelectorAll('.error-campo').forEach(error => error.remove());
    contenedorCampos.querySelectorAll('.campo-invalido').forEach(input => input.classList.remove('campo-invalido'));
}

/**
 * EVENTO 2: Envío de respuestas del formulario para procesar la predicción (/predecir)
 */
formPrediccion.addEventListener('submit', async (e) => {
    e.preventDefault();

    // Si algún campo está mal escrito, se marca en el formulario y no se envía nada
    if (!validarCampos()) {
        seccionResultado.style.display = 'none';
        return;
    }

    // Capturar de forma automática los datos estructurados del formulario
    const formDataObj = new FormData(formPrediccion);
    const datosUsuario = {};

    // Transformar los valores ingresados a un Mapa simple (Clave: Nombre Atributo, Valor: Selección/Valor)
    formDataObj.forEach((value, key) => {
        datosUsuario[key] = value;
    });

    try {
        textoResultado.textContent = "Computando algoritmo de predicción en WEKA...";
        seccionResultado.style.display = 'block';

        // Enviar el JSON mapeado al endpoint especializado del ApiController
        const response = await fetch(`${API_BASE_URL}/predecir`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(datosUsuario) // Conversión a cadena de texto JSON compatible
        });

        if (!response.ok) {
            const mensajeErrorBackend = await response.text();
            throw new Error(mensajeErrorBackend || `Error en el cálculo: ${response.status}`);
        }

        // El backend responde con un PredictionResultDTO (resultado, probabilidades y avisos)
        const resultadoFinal = await response.json();
        
        // Desplegar el veredicto en la zona de resultados
        renderizarResultado(resultadoFinal);

    } catch (error) {
        console.error(error);
        detalleResultado.innerHTML = '';
        textoResultado.textContent = `Error en predicción: ${error.message}`;
    }
});

/**
 * FUNCIÓN: Muestra el resultado principal y, si existen, los avisos y las probabilidades
 * @param {Object} resultado PredictionResultDTO devuelto por el backend
 */
function renderizarResultado(resultado) {
    textoResultado.textContent = resultado.resultado;
    detalleResultado.innerHTML = '';

    // Avisos sobre valores fuera de lo que conoce el modelo
    if (resultado.avisos && resultado.avisos.length > 0) {
        detalleResultado.appendChild(crearCajaAvisos(resultado.avisos));
    }

    // Tabla de probabilidades por clúster (solo modelos de clustering)
    if (resultado.probabilidades) {
        detalleResultado.appendChild(crearTablaProbabilidades(resultado.probabilidades));
    }
}

/**
 * FUNCIÓN: Construye la caja de advertencia con un renglón por valor sospechoso
 * @param {Array} avisos Lista de textos devueltos por el backend
 */
function crearCajaAvisos(avisos) {
    const caja = document.createElement('div');
    caja.className = 'aviso-resultado';

    const titulo = document.createElement('p');
    titulo.textContent = '⚠️ Estos valores están muy fuera de lo que conoce el modelo; el resultado puede no ser confiable:';
    caja.appendChild(titulo);

    const lista = document.createElement('ul');
    avisos.forEach(aviso => {
        const elemento = document.createElement('li');
        elemento.textContent = aviso;
        lista.appendChild(elemento);
    });
    caja.appendChild(lista);
    return caja;
}

/**
 * FUNCIÓN: Construye una tabla simple "Grupo | Probabilidad"
 * @param {Object} probabilidades Mapa nombre del clúster -> porcentaje
 */
function crearTablaProbabilidades(probabilidades) {
    const tabla = document.createElement('table');
    tabla.className = 'tabla-probabilidades';
    tabla.innerHTML = '<thead><tr><th>Grupo</th><th>Probabilidad</th></tr></thead>';

    const cuerpo = document.createElement('tbody');
    Object.entries(probabilidades).forEach(([grupo, porcentaje]) => {
        const fila = document.createElement('tr');
        const celdaGrupo = document.createElement('td');
        const celdaPorcentaje = document.createElement('td');
        celdaGrupo.textContent = grupo;
        celdaPorcentaje.textContent = `${porcentaje} %`;
        fila.append(celdaGrupo, celdaPorcentaje);
        cuerpo.appendChild(fila);
    });

    tabla.appendChild(cuerpo);
    return tabla;
}
