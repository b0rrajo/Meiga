# MEIGA

Gestor de bibliotecas en **JavaFX 21** con base de datos **SQLite**. Serve para
bibliotecas escolares e para bibliotecas públicas ou doutro tipo. A interface está
dispoñible en español, galego, catalán/valenciano, éuscaro e aranés.

Un único proxecto vale para os tres sistemas: o mesmo código e os mesmos scripts
xeran o instalador de Windows, Linux e macOS. A versión só se indica nun sitio, o
`pom.xml`.

## Funcións

| Separador | Atallo | Que fai |
|---|---|---|
| Empréstimos | F2 | Rexistra empréstimos, devolucións e renovacións. Funciona con lectores de código de barras e controla os límites e os atrasos. Imprime a listaxe de empréstimos e **avisos de atraso** (un por lector). |
| Catálogo | F3 | Obras e exemplares, con signatura suxerida. Permite importar e exportar en CSV e MARCXML e **imprimir** fichas, a listaxe do catálogo e **etiquetas de exemplar con código de barras**. |
| Lectores | F4 | Lectores e o seu historial, importación desde CSV e cambio de curso. Xera **carnés de lector con código de barras** e imprime listaxes e historiais. |
| Consulta | F5 | Busca tipo OPAC, sen distinguir maiúsculas nin acentos. Imprime fichas ou a lista de resultados. |
| Listaxes | F6 | Informes e estatísticas, que se poden **imprimir** ou exportar a CSV. |
| Utilidades | F7 | Configuración, tipo de biblioteca (módulo escolar) e copias de seguridade (só administración). |
| Usuarios | F8 | Contas do persoal e roles (só administración). |

### Carnés e etiquetas con código de barras

- **Carnés:** en Lectores, botón **Carnés…** ou menú **Imprimir**. Teñen tamaño de
  tarxeta de crédito (85,6 × 54 mm), 10 por folla A4, co logo, o nome da biblioteca,
  o nome do lector, o número, o curso (no modo escolar), un texto de validez e un
  **código de barras Code 128** co número de lector. Ese código pódese ler co lector
  de códigos de barras no mostrador de empréstimos.
- **Etiquetas:** en Catálogo → Imprimir. Miden 63,5 × 38,1 mm (follas de 3 × 7) e
  levan a signatura, o título e o código de barras do número de rexistro. Pódese
  indicar en que posición empezar, para aproveitar follas xa empezadas.
- O código de barras xérase no propio programa, sen bibliotecas externas
  (`util/Code128.java`). Debúxase en formato vectorial, así que se imprime nítido.

### Impresión

Todo o que se imprime abre primeiro unha **vista previa**. Nela pódese escoller
orientación vertical ou horizontal antes de imprimir. As páxinas levan cabeceira
co nome da biblioteca, o título e a data, e pé con «Páxina X de Y». Para gardar en
PDF, escolla unha impresora PDF do sistema («Microsoft Print to PDF», «Imprimir a
ficheiro»…).

### Idiomas

- **Español** é o idioma por defecto. Os outros son as linguas cooficiais:
  **galego**, **catalán/valenciano**, **éuscaro** e **aranés**.
- **Windows:** o instalador ten unha páxina **«Idioma do programa»**. Para
  instalacións desatendidas, por exemplo en todos os equipos dun centro:
  `MEIGA-1.1.0-instalador.exe /VERYSILENT /IDIOMA=gl`
- **Linux e macOS:** os seus instaladores non permiten preguntas, así que o programa
  pregunta o idioma **no primeiro arranque** (con español seleccionado por defecto).
- **Cambiar o idioma:** desde o menú **Idioma** ou desde o selector da pantalla de
  inicio de sesión. O cambio aplícase ao momento, sen pechar a sesión, e lémbrase
  para os seguintes arranques (`~/Meiga/preferencias.properties`).
- Tamén se pode forzar un idioma ao arrancar: `-Dmeiga.idioma=ca`.

> As traducións ao **éuscaro** e ao **aranés** son automáticas e convén que as
> revise unha persoa nativa antes de distribuír o programa. Ver «Traducións» máis
> abaixo.

### Inicio de sesión e roles

| Rol | Acceso |
|---|---|
| Administración | Todo, incluídos Utilidades e Usuarios |
| Biblioteca | Empréstimos, Catálogo, Lectores, Consulta e Listaxes |
| Consulta | Só Consulta |

Detalles:
- Hai unha **consulta pública** sen contrasinal, pensada para un ordenador do alumnado.
- Os contrasinais gárdanse con PBKDF2.
- Despois de 5 intentos fallidos o acceso bloquéase 30 segundos.
- A sesión péchase soa tras 20 minutos sen actividade.

### Módulo escolar

Escóllese na configuración inicial e pódese cambiar en Utilidades. Se está
desactivado (bibliotecas públicas), desaparecen o curso, o grupo, o cambio de curso
e a listaxe por curso, e os tipos de lector pasan a ser os dunha biblioteca xeral.

## Desenvolvemento

O único requisito é o **JDK 21**, por exemplo [Eclipse Temurin](https://adoptium.net).
Maven non hai que instalalo, porque o proxecto inclúe o **Maven Wrapper**: `mvnw`
en Linux e macOS e `mvnw.cmd` en Windows. A primeira vez descarga Maven
automaticamente.

```bash
./mvnw test           # probas            (Windows: mvnw.cmd test)
./mvnw javafx:run     # executar          (Windows: mvnw.cmd javafx:run)
```

No IDE ábrese como proxecto Maven (`pom.xml`) e lánzase a clase
`gal.biblioteca.Launcher`.

## Xerar os instaladores

Cada instalador xérase no seu propio sistema, porque `jpackage` non permite
compilación cruzada. Os instaladores levan Java dentro: os equipos onde se instale
o programa non precisan ter nada instalado.

| Sistema | Preparación (só a primeira vez) | Xerar | Resultado en `target/instalador/` |
|---|---|---|---|
| **Windows** | `packaging\preparar-windows.bat` (Temurin 21 + Inno Setup 6) | `packaging\instalador-windows.bat` | `MEIGA-<versión>-instalador.exe` con escolla de idioma |
| **Linux** (Ubuntu, Zorin, Mint, Debian…) | `bash packaging/preparar-linux.sh` | `bash packaging/instalador-linux.sh` | `meiga_<versión>_amd64.deb` |
| **macOS** | `brew install --cask temurin@21` | `bash packaging/instalador-macos.sh` | `MEIGA-<versión>.dmg` |

Outras opcións:
- **Windows:** `packaging\instalador-windows.bat app-image` xera un cartafol
  portable (`target\app-image\MEIGA\MEIGA.exe`) e non precisa Inno Setup.
  `... msi` xera un `.msi` sen páxina de idioma e precisa WiX 3.
- **Linux:** `bash packaging/instalador-linux.sh rpm` xera un `.rpm` (precisa
  `rpm-build`), e `... app-image` un cartafol portable.

Os scripts de Linux e macOS buscan sós un JDK 21 que inclúa `jpackage` e `jmods`, e
o seu código común está en `packaging/comun.sh`.

**Nova versión:** cambie só `<version>` no `pom.xml`. Os instaladores e a ventá
«Acerca de» collen a versión de aí. Os datos de cada usuario (`~/Meiga/meiga.db`)
non se tocan ao actualizar.

## Traducións

Os textos do código están en galego dentro de `tr("…")`, e ese texto en galego é a
clave da tradución. As traducións están en `src/main/resources/i18n/<idioma>.txt`,
unha por liña:

```
Novo rexistro ==> Nuevo registro
Eliminar o exemplar {0}? ==> ¿Eliminar el ejemplar {0}?
```

- `{0}`, `{1}`… son valores variables. Hai que conservalos, pero pódense mover
  dentro da frase.
- Se falta unha tradución, móstrase a española e, se tampouco existe, o galego.
- A proba `I18nTest` falla se un texto do código non ten tradución ao español, e
  avisa cando faltan traducións noutros idiomas.

## Estrutura

```
pom.xml, mvnw, mvnw.cmd, .mvn/   proxecto Maven e Maven Wrapper
src/main/java/gal/biblioteca/
├── App.java, Launcher.java      xanela principal, sesión, menú Idioma
├── i18n/                        I18n (traducións e preferencias), Idioma
├── auth/  db/  dao/  model/     usuarios, SQLite, acceso a datos, modelos
├── io/                          importación/exportación (CSV, MARCXML)
├── util/                        Code128 (códigos de barras), Texto, Csv
└── ui/                          pantallas e diálogos
    └── impresion/               vista previa, páxinas, carnés, etiquetas, fichas
src/main/resources/
├── i18n/es|ca|eu|oc.txt         traducións
├── styles.css, impresion.css    estilos da aplicación e da impresión
└── icon.png, logo.png, meiga.properties
packaging/
├── comun.sh                     código común Linux/macOS (JDK, versión)
├── preparar-linux.sh, preparar-windows.bat
├── instalador-linux.sh, instalador-macos.sh, instalador-windows.bat
├── windows/meiga.iss            instalador Inno Setup (páxina de idioma)
└── icon.ico, icon.icns, icon.png
exemplos/                        CSV de exemplo (lectores e catálogo)
```

## Importar e exportar

**Catálogo:** CSV ou MARCXML (MARC21, cos exemplares no campo 952 como en Koha).
- As obras existentes non se duplican.
- Os exemplares cun número de rexistro que xa existe omítense.
- Recoñécense as cabeceiras do CSV e os tipos de documento en calquera dos idiomas
  do programa.

**Lectores:** CSV con cabeceira. A única columna obrigatoria é `nome`.

## Modelo de datos

As táboas son `fondos`, `exemplares`, `lectores`, `emprestimos`, `usuarios` e
`config`. A versión do esquema gárdase en `PRAGMA user_version`, e as bases de
datos antigas actualízanse soas. Os tipos de documento e de lector gárdanse en
galego, para que a base de datos sexa a mesma en todos os idiomas, e tradúcense
ao amosalos.
