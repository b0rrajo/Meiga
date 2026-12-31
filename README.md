<p align="center">
  <img src="https://github.com/b0rrajo/Meiga/blob/master/packaging/moucho.png" alt="Logo Meiga" width="100">
</p>
<h3 align="center">MEIGA</h3>

Meiga é un xestor de catálogo e emprésitos que facilita o traballo diário das bibliotecas públicas, escolares e de outros ámbitos. A aplicación ten como inspiración, a súa versión homónima desenvolta pola Xunta de Galicia para dar cobertura a tódalas bibliotecas dentro do territorio galego.

Esta nova versión abandona os anticuados servizos que usaba a súa predecesora como Microsoft Access Database (.mdb) e abarca o seu uso e compatibilidade en sistemas operativos mais modernos de Windows, Linux e macOS

## Funcións básicas
Meiga inclúe as seguintes funcións, cada unha accesible dende os menús da ventana principal ou ben, dende as teclas de función F2 - F8
| Función | Atallo | Descripción |
|---|---|---|
| Empréstimos | F2 | Rexistra empréstimos, devolucións e renovacións. Funciona con lectores de código de barras e controla os límites e os atrasos. Imprime a listaxe de empréstimos e **avisos de atraso** (un por lector). |
| Catálogo | F3 | Obras e exemplares, con signatura suxerida. Permite importar e exportar en CSV e MARCXML e **imprimir** fichas, a listaxe do catálogo e **etiquetas de exemplar con código de barras**. |
| Lectores | F4 | Lectores e o seu historial, importación desde CSV e cambio de curso. Xera **carnés de lector con código de barras** e imprime listaxes e historiais. |
| Consulta | F5 | Busca tipo OPAC, sen distinguir maiúsculas nin acentos. Imprime fichas ou a lista de resultados. |
| Listaxes | F6 | Informes e estatísticas, que se poden **imprimir** ou exportar a CSV. |
| Utilidades | F7 | Configuración, tipo de biblioteca (módulo escolar) e copias de seguridade (só administración). |
| Usuarios | F8 | Contas do persoal e roles (só administración). |

>[!NOTE]
>Se desexa consultar mais información dalgúnha función en específico, consulte o manual da aplicación ou a Wiki deste repositorio

## Carnés e etiquetas con código de barras
Meiga permite a xeración de carnés de lector para cada usuario da biblioteca, así como etiquetas de catalogación de libros
- **Carnés:** en Lectores, botón **Carnés…** ou menú **Imprimir**. Teñen tamaño de
  tarxeta de crédito (85,6 × 54 mm), 10 por folla A4, co logo, o nome da biblioteca,
  o nome do lector, o número, o curso (no modo escolar), un texto de validez e un
  **código de barras Code 128** co número de lector. Ese código pódese ler co lector
  de códigos de barras no mostrador de empréstimos.
- **Etiquetas:** en Catálogo → Imprimir. Miden 63,5 × 38,1 mm (follas de 3 × 7) e
  levan a signatura, o título e o código de barras do número de rexistro. Pódese
  indicar en que posición empezar, para aproveitar follas xa empezadas.
>[!NOTE]
>O código de barras xérase no propio programa, sen bibliotecas externas
>(`util/Code128.java`). Debúxase en formato vectorial, así que se imprime nítido.

## Idiomas
Meiga está dispoñible en diferentes idiomas, principalmente en Español e nas línguas cooficiais como Galego, Catalán, Éuscaro, etc...
- **Windows:** o instalador dispón unha páxina **«Idioma do programa»**.
- **Linux e macOS:** O programa pregunta o idioma **no primeiro arranque** (con español seleccionado por defecto).
>[!NOTE]
> Pódese cambiar o idioma desde o menú **Idioma** ou desde o selector da pantalla de inicio de sesión. O cambio aplícase ao momento, sen pechar a sesión.

>[!WARNING]
> As traducións ao **éuscaro** e ao **aranés** son automáticas e convén que as
> revise unha persoa nativa antes de distribuír o programa. Ver «Traducións» máis
> abaixo.

## Contas de usuario e permisos
Meiga tamén está pensado para o seu uso como punto de consulta, sendo posible que calquer usuario poida consultar o catálogo sen necesidade de achegarse ao mostrador para solicitar dita información.
| Tipo de usuario | Permisos |
|---|---|
| Administración | Todo, incluídos Utilidades e Usuarios |
| Biblioteca | Empréstimos, Catálogo, Lectores, Consulta e Listaxes |
| Consulta | Só Consulta |

A ter en conta:
- Os contrasinais gárdanse con PBKDF2.
- Despois de 5 intentos fallidos o acceso bloquéase 30 segundos.
- A sesión péchase soa tras 20 minutos sen actividade.

## Módulo escolar
Como se indicou anteriormente, Meiga está pensado para todo tipo de bibliotecas, tamén permite o seu uso de forma axeitada nos centros educativos co "Módulo escolar". Esto permite habilitar diferentes características e outros elementos que poden ser de especial interese:
- Xestión de cursos
- Movementos de alumnado
- Tipos de lector: Alumnado, profesorado, familiares
- Listaxes de alumnado
- Catalogo público

Para activalo, escóllese na configuración inicial e pódese cambiar en Utilidades.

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
- Se nalgún arquivo non se atopa unha traducción, o programa recurre á traducción do idioma por defecto (neste caso, o Español)
- A proba `I18nTest` falla se un texto do código non ten tradución ao español, e
  avisa cando faltan traducións noutros idiomas.

## Importar e exportar
Para importar ou exportar contido en Meiga, recomendamos seguir estes pasos.

**Catálogo:** CSV ou MARCXML (MARC21, cos exemplares no campo 952 como en Koha).
- As obras existentes non se duplican.
- Os exemplares cun número de rexistro que xa existe omítense.
- Recoñécense as cabeceiras do CSV e os tipos de documento en calquera dos idiomas
  do programa.

**Lectores:** CSV con cabeceira. A única columna obrigatoria é `nome`.

## Modelo de datos e tecnoloxías
Meiga está contruído con JavaFX 21 e SQLite, facendo que o programa sexa lixeiro para a meirande parte dos equipos

As táboas son `fondos`, `exemplares`, `lectores`, `emprestimos`, `usuarios` e
`config`. A versión do esquema gárdase en `PRAGMA user_version`, e as bases de
datos antigas actualízanse soas. Os tipos de documento e de lector gárdanse en
galego, para que a base de datos sexa a mesma en todos os idiomas, e tradúcense
ao amosalos.

## Licencia de uso
Meiga distribuese a través da seguinte [licencia](https://github.com/b0rrajo/Meiga/blob/master/LICENSE.md), **o propietario do repositorio RESERVASE CALQUERA DEREITO de engadir, suprimir, modificar ou cambiar na súa totalidade a licencia exposta neste repositorio, ditos cambios teran efecto nas versións posteriores do programa A EXCEPCIÓN DE AQUELES CASOS ONDE SE INDIQUE O CONTRARIO**
