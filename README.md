# Lector y Ejecutor de Modelos de Minería de Datos (WEKA)

Este proyecto permite cargar modelos binarios de Weka (`.model`) y realizar predicciones a través de una API REST.  
Está diseñado para ser **genérico**, adaptable a cualquier modelo de clasificación o regresión entrenado en WEKA.

---

## 📦 ¿Qué hace?

- 📥 Carga un archivo `.model` desde el frontend.
- 🔍 Extrae automáticamente los metadatos del modelo (atributos, tipos, opciones categóricas).
- 📋 Genera dinámicamente un formulario con los campos requeridos.
- 🧠 Recibe los datos ingresados por el usuario y ejecuta la predicción.
- 📤 Devuelve el resultado de la predicción en formato texto.

---

## ⚙️ Requisitos para ejecutar

- **Java JDK 21 o superior**
- **Internet en la primera ejecución**
- **WEKA**

---

## 🚀 ¿Cómo ejecutarlo?

### Antes de empezar: verifica Java

```bash
java -version
javac -version
```

Ambos deben mostrar **21 o superior**. Si el comando no existe o la versión es menor:

1. Instala un JDK 21.
2. Configura la variable `JAVA_HOME` con la carpeta del JDK y agrega su subcarpeta `bin` al `PATH`.
3. Cierra la terminal, abre otra y repite la verificación.

Después, clona o descarga el proyecto

## 🚀 ¿Cómo ejecutarlo?

Abre una terminal en la carpeta donde está `pom.xml`.

```bash
# Windows (PowerShell)
.\mvnw.cmd spring-boot:run

# Mac o Linux
sh mvnw spring-boot:run
```

Abre <http://localhost:8080> y carga tu modelo.

Para detener la app, presiona `Ctrl + C`.
