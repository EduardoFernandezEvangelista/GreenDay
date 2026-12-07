<p align="center">
  <img src="GreenDay/src/main/resources/static/images/logo-green-day.png" alt="Logo do GreenDay" width="160">
</p>

<h1 align="center">GreenDay</h1>

<p align="center">
  Sistema integrado para gestão e monitoramento de propriedades agropecuárias,<br>
  com sensores IoT, irrigação automatizada e assistente de inteligência artificial.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.3.2">
  <img src="https://img.shields.io/badge/MySQL-8.0%2B-4479A1?logo=mysql&logoColor=white" alt="MySQL 8.0+">
  <img src="https://img.shields.io/badge/Flutter-Dart-02569B?logo=flutter&logoColor=white" alt="Flutter e Dart">
  <img src="https://img.shields.io/badge/ESP32-Arduino-E7352C?logo=espressif&logoColor=white" alt="ESP32">
  <img src="https://img.shields.io/badge/Gradle-8.10-02303A?logo=gradle&logoColor=white" alt="Gradle 8.10">
</p>

Projeto de conclusão de curso (TCC) do SENAI, desenvolvido em equipe.

## Sumário

- [1. Sobre o projeto](#1-sobre-o-projeto)
- [2. A empresa fictícia GreenDay](#2-a-empresa-fictícia-greenday)
- [3. Objetivos e funcionalidades](#3-objetivos-e-funcionalidades)
- [4. Conhecimentos e tecnologias aplicados](#4-conhecimentos-e-tecnologias-aplicados)
- [5. Arquitetura e organização do repositório](#5-arquitetura-e-organização-do-repositório)
- [6. Funcionamento geral do sistema](#6-funcionamento-geral-do-sistema)
- [7. Instalação e execução](#7-instalação-e-execução)
- [8. Aprendizados e conhecimentos desenvolvidos](#8-aprendizados-e-conhecimentos-desenvolvidos)
- [9. Equipe e créditos](#9-equipe-e-créditos)
- [10. Considerações finais](#10-considerações-finais)
- [11. Licença e uso](#11-licença-e-uso)

## 1. Sobre o projeto

O GreenDay é um trabalho final de curso desenvolvido por uma equipe de estudantes. O objetivo foi colocar em prática o que foi estudado ao longo da formação: planejamento, análise, modelagem, programação, integração entre tecnologias, testes e trabalho colaborativo.

O projeto reúne áreas que costumam ser estudadas separadamente, como desenvolvimento de back-end em Java, interfaces web, banco de dados, aplicativo móvel, APIs REST, sistemas embarcados com ESP32, segurança da informação e inteligência artificial. Todas elas foram pensadas para funcionar como uma única solução, do sensor instalado no campo até a tela do produtor.

O desenvolvimento foi feito em equipe. Cada integrante ficou responsável por uma parte do trabalho, e a integração entre essas partes exigiu comunicação constante e acordos claros sobre como os módulos se comunicam, como os formatos das requisições e das respostas da API. Os integrantes estão listados na seção [Equipe e créditos](#9-equipe-e-créditos).

## 2. A empresa fictícia GreenDay

A GreenDay é uma empresa fictícia, criada exclusivamente como parte da proposta acadêmica. Ela não é uma organização real e não possui atividade comercial. A proposta é desenvolver soluções tecnológicas para pequenos e médios negócios do setor agropecuário, aproximando ferramentas digitais da rotina de produtores e empreendedores rurais.

Na prática, o sistema facilita o acompanhamento das propriedades, o monitoramento de condições ambientais como temperatura, umidade do ar e umidade do solo, o controle da irrigação e a organização das informações de cultivo em um só lugar. Com isso, a GreenDay busca apoiar decisões de manejo, reduzir o trabalho manual e fazer um uso mais cuidadoso da água.

## 3. Objetivos e funcionalidades

O projeto tem como objetivo oferecer um sistema integrado para gerenciar e monitorar propriedades agropecuárias. A tabela a seguir descreve as funcionalidades presentes no código-fonte.

| Área | Funcionalidades implementadas |
|---|---|
| Propriedades | Cadastro, edição e exclusão de propriedades, com localização a partir do CEP (consulta ao ViaCEP) e painel de resumo por propriedade. |
| Usuários e acesso | Cadastro por formulário, por conta Google ou por telefone; perfis `ADMIN` e `PRODUTOR`; administração de contas (ativar, desativar, excluir e promover); edição do próprio perfil. |
| Sensores e dispositivos | Cadastro de sensores por tipo (umidade do solo, umidade do ar, temperatura, luminosidade, pH do solo e chuva); busca de ESP32 na rede local; leituras periódicas e gráficos das últimas 24 horas. |
| Irrigação | Agendamento, início, conclusão e cancelamento de irrigações; cálculo da lâmina de água por cultura; agendamento automático quando o solo está seco e não há chuva relevante registrada. |
| Automação da bomba | Modo automático, em que o próprio firmware controla a bomba pela umidade do solo, e modo manual, com comando pelo site ou pelo botão físico; tempo máximo de funcionamento com geração de alerta. |
| Clima | Condições atuais e histórico por propriedade, obtidos pela API Open-Meteo. |
| Culturas e catálogos | Cadastro de culturas com área ocupada; catálogo de referência com 61 culturas, 45 pragas, regiões agrícolas de 27 unidades federativas e 59 janelas de zoneamento; inclusão de culturas pesquisadas pela IA. |
| Alertas | Alertas de seca, umidade alta ou baixa, dispositivo offline e falhas ou tempo excedido da bomba, com marcação de leitura. |
| Relatórios | Resumo do período, recomendações e exportação para Excel, com estimativa de custos de água e energia configuráveis. |
| Assistente de IA | Chat sobre temas agrícolas com contexto da propriedade, memória de informações indicadas pelo produtor, histórico com avaliação das respostas e sugestões proativas diárias. |

## 4. Conhecimentos e tecnologias aplicados

### Programação orientada a objetos

O backend é organizado em camadas. Os controllers recebem as requisições e devolvem as respostas, os services concentram as regras de negócio, os repositories fazem o acesso ao banco e as entidades representam os dados do domínio. Objetos de transferência (DTOs) separam o que entra e sai da API do modelo interno, e enums como `Role`, o status das irrigações e o tipo dos alertas deixam explícitos os estados possíveis do sistema.

### Metodologias ágeis (Scrum)

A equipe organizou o trabalho com base em conceitos do Scrum. As atividades foram divididas entre os integrantes, o andamento foi acompanhado com frequência e o sistema cresceu por entregas incrementais, o que ajudou a manter o backend, o site, o aplicativo e o firmware do ESP32 alinhados entre si.

### Backend

| Tecnologia | Papel no projeto |
|---|---|
| Java 21 | Linguagem do backend, com recursos modernos como records. |
| Spring Boot 3.3.2 | Base da aplicação, com configuração automática e servidor embutido. |
| Spring Web | Criação dos endpoints REST e das páginas do site. |
| Spring Data JPA | Persistência das entidades e consultas ao banco. |
| Spring Security | Autenticação, autorização por perfil e proteção dos endpoints. |
| Spring Validation | Validação dos dados recebidos nas requisições. |
| Spring Scheduling | Tarefas periódicas: monitoramento dos ESP32, controle da bomba, irrigação automática, sugestões diárias e limpeza de leituras antigas. |
| Thymeleaf | Renderização das páginas do site no servidor. |
| Apache POI | Geração das planilhas Excel dos relatórios. |
| Lombok | Redução de código repetitivo, como getters e construtores. |
| Gradle 8.10 (wrapper) | Build, gerenciamento de dependências e execução. |

O backend é o centro do sistema. Ele autentica os usuários, aplica as regras de cada perfil, verifica se cada propriedade pertence ao usuário que a acessa, grava as leituras, executa as rotinas automáticas e conversa com serviços externos. Ele também serve as páginas do site, de modo que a interface web e o aplicativo usam as mesmas regras.

### Banco de dados

O banco é o MySQL, acessado pelo Spring Data JPA com o Hibernate como provedor de persistência. O projeto mapeia 17 entidades, entre elas usuários, propriedades, culturas, sensores, leituras de sensores, leituras dos dispositivos, irrigações, alertas, clima e catálogos. As propriedades ligam o restante dos dados ao usuário proprietário.

A propriedade `spring.jpa.hibernate.ddl-auto=update` cria e atualiza as tabelas na inicialização, sem perda dos dados existentes. As leituras dos dispositivos mais antigas que o período configurado (30 dias por padrão) são removidas todos os dias, o que mantém o tamanho do banco sob controle. A persistência permite que o histórico de medições, as irrigações e os alertas sobrevivam a reinícios e sirvam de base para gráficos e relatórios.

### Desenvolvimento web

O site é formado por páginas Thymeleaf renderizadas no servidor, com folhas de estilo separadas por página (CSS) e scripts em JavaScript puro, sem frameworks de interface. Cada página carrega o seu script, que busca dados na API com `fetch` e atualiza a tela. Os gráficos de sensores e de clima são desenhados como SVG pelo próprio JavaScript, e o layout usa media queries para se adaptar a telas menores.

### Desenvolvimento mobile (Flutter)

O aplicativo foi desenvolvido com Flutter e Dart e usa o pacote `webview_flutter`. Em vez de reimplementar as telas, ele carrega as páginas oficiais do GreenDay: no Android, em uma WebView; na versão web, dentro de um iframe. Assim, menus, formulários, permissões e regras de negócio ficam centralizados no backend, e uma alteração no site também passa a valer no aplicativo.

O endereço do servidor é informado na execução, por uma variável de compilação (`GREENDAY_SERVER_URL`). Essa configuração permite usar o aplicativo com o navegador, com o emulador Android ou com um celular na mesma rede do computador que executa o backend.

### APIs e integração de sistemas

A comunicação segue o padrão REST, com requisições e respostas em JSON e autenticação por token. As rotas ficam sob o prefixo `/api` e são organizadas por recurso. A tabela resume os principais grupos.

| Recurso | Exemplos de rotas |
|---|---|
| Autenticação | `POST /api/auth/login`, `POST /api/auth/cadastro`, `GET /api/auth/me` |
| Propriedades | `GET /api/propriedades`, `GET /api/propriedades/{id}/dashboard` |
| Sensores | `GET /api/propriedades/{propriedadeId}/sensores`, `GET /api/propriedades/{propriedadeId}/sensores/{sensorId}/grafico` |
| Dispositivos ESP32 | `GET /api/esp32/descobrir`, `POST /api/esp32/propriedades/{propriedadeId}/registrar`, `POST /api/esp32/propriedades/{propriedadeId}/dispositivos/{esp32Id}/controle/bomba` |
| Irrigação | `GET /api/propriedades/{propriedadeId}/irrigacoes`, `POST /api/propriedades/{propriedadeId}/irrigacoes/auto/executar` |
| Clima | `GET /api/propriedades/{propriedadeId}/clima/atual` |
| Alertas | `GET /api/propriedades/{propriedadeId}/alertas` |
| Relatórios | `GET /api/propriedades/{propriedadeId}/relatorios/excel` |
| Assistente de IA | `POST /api/ia/perguntar`, `GET /api/ia/historico` |
| Catálogos | `GET /api/catalogo/culturas`, `GET /api/catalogo/pragas` |

A integração com o ESP32 é feita pelo backend, que atua como cliente na rede local. Ele consulta os dispositivos por HTTP e envia comandos, sempre com o cabeçalho `X-GreenDay-Device-Key`. O firmware só responde a requisições que apresentam a chave correta. A busca de dispositivos percorre apenas a rede local do servidor.

Com serviços externos, o backend consome APIs públicas: Open-Meteo para o clima, ViaCEP para endereços e a API Gemini para o assistente e as sugestões.

### Internet das Coisas (IoT)

O firmware, chamado `Orvalho`, roda em um ESP32 e é programado em C++ com o framework Arduino. Ele mede temperatura e umidade do ar, mede a umidade do solo, mostra o estado no display OLED, aciona a bomba por um relé e mantém um servidor HTTP local com rotas de status, sensores, diagnóstico, modo e bomba.

| Componente | Função no sistema |
|---|---|
| ESP32 | Microcontrolador com Wi-Fi, que executa o firmware e o servidor HTTP local. |
| Sensor DHT11 | Mede a temperatura e a umidade do ar. |
| Sensor capacitivo de umidade do solo | Lê a umidade do solo com várias amostras por leitura, para reduzir ruído. |
| Display OLED SSD1306 (128 x 64) | Mostra leituras, estado da bomba, modo de operação e status da conexão. |
| Relé | Aciona a bomba de irrigação. |
| Botões físicos | Um alterna entre o modo automático e o manual; o outro liga e desliga a bomba quando o modo manual está ativo. |

Com esses componentes, a IoT registra o que acontece no campo sem a necessidade de visitas constantes e transforma as medições em informação útil. No modo automático, o ESP32 liga a bomba quando o solo fica seco e a desliga quando atinge o nível de umidade desejado. Entre os dois limites, ele mantém o estado anterior, o que evita acionamentos repetidos. Se o sensor de solo falhar, a bomba é desligada por segurança.

### Inteligência artificial

O assistente e as sugestões usam o modelo Gemini, da Google, por meio da API REST da Generative Language. O assistente recebe o contexto cadastrado da propriedade, como culturas, clima, sensores e irrigações, e foi orientado a responder em português e apenas sobre temas agrícolas. Quando a resposta indica risco, como seca, umidade excessiva, praga ou dispositivo sem conexão, a IA escreve linhas padronizadas que o sistema transforma em alertas.

O aprendizado do assistente se baseia em memórias e avaliações, sem treinamento de modelos. Informações que o produtor pede para guardar são usadas como contexto nas próximas perguntas, e cada resposta pode ser avaliada. Quando a IA não está disponível, as sugestões de irrigação e as sugestões diárias são calculadas por regras locais determinísticas, de modo que o sistema continua útil.

### Segurança da informação

Os mecanismos de segurança confirmados no código são:

- Autenticação com JWT assinado com HMAC, válido por 24 horas. O token é aceito no cabeçalho `Authorization` ou em um cookie `HttpOnly`.
- Senhas armazenadas com BCrypt.
- Controle de acesso por perfil (`ADMIN` e `PRODUTOR`), aplicado na configuração de segurança e em anotações de método.
- Verificação de propriedade em cada operação, para que um usuário não acesse dados de outra conta.
- Login com Google (OAuth2), que cria contas com o perfil `PRODUTOR`.
- Dispositivos ESP32 que só respondem com a chave do dispositivo, e busca de dispositivos limitada à rede local.
- Credenciais fora do código, lidas de variáveis de ambiente.
- Recuperação de senha com link temporário de 15 minutos.

## 5. Arquitetura e organização do repositório

O repositório reúne três partes principais, além da configuração de controle de versão.

```text
TCC/
├── GreenDay/                       Backend Spring Boot e páginas do site
│   ├── docs/                       Guias de acesso por perfil e do primeiro administrador
│   ├── src/main/java/com/greenday/
│   │   ├── config/                 Segurança, seeders de catálogos e administrador inicial
│   │   ├── controller/             Endpoints REST e páginas Thymeleaf
│   │   ├── dto/                    Objetos de entrada e saída da API
│   │   ├── model/                  Entidades JPA e enums
│   │   ├── repository/             Acesso a dados com Spring Data JPA
│   │   ├── security/               JWT, filtro de autenticação e login com Google
│   │   ├── service/                Regras de negócio, IA, irrigação, bomba e integrações
│   │   └── util/                   Utilitários, como a verificação de rede local
│   ├── src/main/resources/
│   │   ├── data/                   Catálogos de culturas, pragas, regiões e zoneamento (JSON)
│   │   ├── static/                 CSS, JavaScript e imagens
│   │   ├── templates/              Páginas Thymeleaf
│   │   └── application.properties  Configurações, lidas de variáveis de ambiente
│   ├── src/test/java/              Testes automatizados
│   ├── Dockerfile                  Geração da imagem para execução em container
│   └── render.yaml                 Configuração de implantação (Render)
├── GreenDay_Flutter/               Aplicativo Flutter (Android e Web)
├── GreenDayIoT/
│   └── Orvalho/Orvalho.ino         Firmware do ESP32
└── .gitignore
```

O backend é o ponto de encontro das demais partes. O site e o aplicativo conversam com ele pelo navegador, e o ESP32 é consultado por ele na rede local. As partes não se comunicam diretamente entre si.

## 6. Funcionamento geral do sistema

O fluxo a seguir mostra como as partes se conectam, do sensor até o produtor:

1. O produtor acessa o GreenDay pelo navegador ou pelo aplicativo Flutter, que exibe as mesmas páginas em uma WebView.
2. As páginas carregam scripts que consultam a API REST com o token JWT. Os resultados aparecem em painéis, tabelas e gráficos.
3. O backend valida o token, aplica as regras do perfil e confirma que a propriedade pertence ao usuário antes de responder.
4. O MySQL armazena usuários, propriedades, culturas, sensores, leituras, irrigações e alertas.
5. Serviços externos complementam os dados: o Open-Meteo informa o clima, o ViaCEP completa endereços e a API Gemini responde ao assistente e gera sugestões.
6. O ESP32 lê os sensores, mostra o estado no display, controla o relé da bomba e responde às consultas do backend. Por padrão, o backend coleta as leituras a cada 5 segundos e envia comandos de modo e de bomba quando o produtor solicita ou quando uma irrigação agendada precisa ser executada.
7. Com os dados armazenados, o sistema gera alertas, gráficos e relatórios, e apresenta essas informações ao produtor.

## 7. Instalação e execução

As etapas abaixo consideram o uso do repositório em um ambiente local. Os comandos foram extraídos dos arquivos de configuração do projeto.

### Pré-requisitos

| Ferramenta | Versão | Uso |
|---|---|---|
| JDK | 21 | Compilar e executar o backend. O Gradle não precisa ser instalado, pois o projeto usa o wrapper. |
| MySQL | 8.0 ou superior | Banco de dados. |
| Flutter SDK | Compatível com Dart 3.3 ou superior | Execução do aplicativo. |
| Arduino IDE ou PlatformIO | Com suporte à placa ESP32 | Gravação do firmware. |
| Chave da API Gemini | Opcional | Assistente e sugestões de IA. |
| Credenciais OAuth2 do Google | Opcional | Login com conta Google. |

### Configuração do banco de dados

Crie um usuário dedicado para a aplicação, em vez de usar o administrador do MySQL. O banco `greenday` é criado automaticamente na primeira execução se o usuário tiver permissão para isso, mas também é possível criá-lo manualmente:

```sql
CREATE DATABASE IF NOT EXISTS greenday CHARACTER SET utf8mb4;
CREATE USER '<usuario-do-banco>'@'localhost' IDENTIFIED BY '<senha-do-banco>';
GRANT ALL PRIVILEGES ON greenday.* TO '<usuario-do-banco>'@'localhost';
FLUSH PRIVILEGES;
```

### Configuração das variáveis de ambiente

O sistema lê as credenciais e as chaves de variáveis de ambiente. Gere valores próprios para cada ambiente e nunca os grave no código ou no repositório.

| Variável | Obrigatória | Finalidade |
|---|---|---|
| `DB_URL` | Não | URL JDBC do MySQL. O padrão aponta para o banco `greenday` em `localhost:3306`. |
| `DB_USERNAME` | Sim | Usuário do banco de dados. |
| `DB_PASSWORD` | Sim | Senha do usuário do banco de dados. |
| `GREENDAY_JWT_SECRET` | Sim | Chave de assinatura dos tokens, em Base64. Pode ser gerada com `openssl rand -base64 64`. |
| `GREENDAY_IOT_DEVICE_TOKEN` | Sim, se houver ESP32 | Chave enviada aos dispositivos. Deve ser igual à constante `API_TOKEN` do firmware. |
| `GEMINI_API_KEY` | Não | Chave da API Gemini. Sem ela, o assistente fica indisponível e as sugestões usam regras locais. |
| `GOOGLE_CLIENT_ID` e `GOOGLE_CLIENT_SECRET` | Não | Credenciais OAuth2 para o login com Google. |
| `GREENDAY_ADMIN_EMAIL`, `GREENDAY_ADMIN_PASSWORD` e `GREENDAY_ADMIN_NAME` | Não | Criação ou promoção do primeiro administrador. Veja `GreenDay/docs/CRIAR-PRIMEIRO-ADMINISTRADOR.md`. |
| `GREENDAY_CORS_ALLOWED_ORIGINS` | Não | Origens adicionais autorizadas, apenas quando a interface é hospedada em outro domínio ou porta. |
| `PORT` | Não | Porta HTTP. O padrão é 8080. |

No Windows (PowerShell), defina as variáveis na mesma janela em que o backend será iniciado:

```powershell
$env:DB_USERNAME = "<usuario-do-banco>"
$env:DB_PASSWORD = "<senha-do-banco>"
$env:GREENDAY_JWT_SECRET = "<chave-base64>"
$env:GREENDAY_IOT_DEVICE_TOKEN = "<chave-do-dispositivo>"
```

No Linux ou macOS, use `export` com os mesmos nomes.

### Inicialização do backend

Entre na pasta do backend e execute o Gradle wrapper:

```bash
cd GreenDay
./gradlew bootRun          # Linux e macOS
gradlew.bat bootRun        # Windows
```

Na primeira execução, o Hibernate cria as tabelas automaticamente. Com a aplicação em execução, acesse `http://localhost:8080/login`. Para criar ou promover o primeiro administrador, siga o guia em `GreenDay/docs/CRIAR-PRIMEIRO-ADMINISTRADOR.md`. Para executar os testes automatizados, use `./gradlew test` (ou `gradlew.bat test`).

O `Dockerfile` do módulo `GreenDay` gera a imagem usada para execução em container, e o `render.yaml` descreve a implantação em uma plataforma de nuvem com um serviço MySQL.

### Inicialização do aplicativo Flutter

Com o backend em execução, entre na pasta do aplicativo e execute:

```bash
cd GreenDay_Flutter
flutter pub get
flutter run -d chrome --dart-define=GREENDAY_SERVER_URL=http://localhost:8080
```

Para o emulador Android, use `--dart-define=GREENDAY_SERVER_URL=http://10.0.2.2:8080`. Em um celular físico, informe o endereço IP do computador na rede local, no formato `http://<ip-do-computador>:8080`.

A pasta `android/` não faz parte do repositório. Para gerá-la, execute `flutter create --platforms=android .` dentro de `GreenDay_Flutter`, que é o mesmo comando usado pelo script `preparar_flutter.bat`.

### Configuração do ESP32

1. Instale o suporte à placa ESP32 no Arduino IDE (ou configure o PlatformIO) e as bibliotecas Adafruit SSD1306, Adafruit GFX, DHT sensor library e ArduinoJson. As bibliotecas `WiFi` e `WebServer` acompanham o núcleo do ESP32.
2. Abra `GreenDayIoT/Orvalho/Orvalho.ino` e defina as constantes `WIFI_SSID`, `WIFI_SENHA` e `API_TOKEN`. O valor de `API_TOKEN` deve ser igual ao de `GREENDAY_IOT_DEVICE_TOKEN` no backend.
3. Conecte os componentes conforme a tabela abaixo.

| Componente | GPIO | Observação |
|---|---|---|
| Sensor DHT11 (dados) | 5 | Temperatura e umidade do ar. |
| Sensor capacitivo de umidade do solo | 34 | Entrada analógica (ADC). |
| Relé da bomba | 15 | Acionamento em nível baixo. |
| Botão de modo | 2 | Entrada com pull-up interno. Ao ser pressionado, conecta o pino ao GND. |
| Botão da bomba | 4 | Atua apenas no modo manual. |
| Display OLED SSD1306 (I2C) | 18 (SDA) e 19 (SCL) | Endereço 0x3C. |

4. Grave o firmware e confira no display OLED o endereço IP e o status da conexão. O ESP32 e o computador que executa o backend precisam estar na mesma rede local.
5. No site, na área de sensores da propriedade, use a busca de dispositivos e registre o ESP32 encontrado.

Antes de compartilhar o código do firmware, substitua as credenciais de rede e a chave do dispositivo por placeholders.

## 8. Aprendizados e conhecimentos desenvolvidos

O GreenDay foi uma oportunidade de aplicar, em um sistema completo, conhecimentos que costumam aparecer em disciplinas separadas. Cada área exigiu decisões concretas, e a integração entre elas mostrou como as escolhas de uma parte afetam as demais.

| Área | Prática no projeto |
|---|---|
| Programação orientada a objetos | Modelagem de entidades, separação em camadas e uso de DTOs e enums. |
| Desenvolvimento web | Páginas renderizadas no servidor, JavaScript puro, consumo de API e gráficos em SVG. |
| Desenvolvimento mobile | Aplicativo Flutter integrado às páginas do servidor. |
| Engenharia de software | Organização do repositório, configuração por ambiente, testes automatizados e documentação de instalação. |
| Banco de dados | Modelagem relacional, persistência com JPA e rotinas de manutenção de dados. |
| APIs e integração | Endpoints REST, autenticação por token e integração com APIs externas e com dispositivos. |
| Segurança da informação | Autenticação, autorização por perfil, senhas com BCrypt e segredos em variáveis de ambiente. |
| Internet das Coisas e automação | Leitura de sensores, controle de atuadores e automação da irrigação. |
| Inteligência artificial aplicada | Uso de um modelo de linguagem com dados reais da propriedade e regras de contingência. |
| Metodologias ágeis e trabalho em equipe | Divisão de tarefas, entregas incrementais e comunicação entre as frentes do projeto. |

O principal propósito acadêmico foi consolidar os conhecimentos do curso na construção de um sistema integrado. Uma solução tecnológica depende de unir software, dados e hardware, e isso só funciona quando a equipe combina o trabalho de cada parte.

## 9. Equipe e créditos

O GreenDay foi desenvolvido coletivamente por uma equipe de estudantes. Cada integrante contribuiu com o planejamento, o desenvolvimento e a integração das partes do sistema.

| Integrante | GitHub | Responsabilidade principal |
|---|---|---|
| Maria Luiza Moreira | [@malumoreiras](https://github.com/malumoreiras) | Desenvolvimento do frontend e participação parcial no backend. |
| Gabriel Henrique | [@gabrielsouza-30](https://github.com/gabrielsouza-30) | Desenvolvimento do frontend e participação parcial no backend. |
| Francisco Jacob | [@Francisco-777](https://github.com/Francisco-777) | Desenvolvimento do frontend e participação parcial no backend. |
| Amanda Oliveira | [@liriuswmandy-gif](https://github.com/liriuswmandy-gif) | Desenvolvimento do frontend e participação parcial no backend. |
| Walter Prestes | [@walterprestes007-bot](https://github.com/walterprestes007-bot) | Desenvolvimento do backend. |
| Davi Saraiva | [@davisrodrigues11-alt](https://github.com/davisrodrigues11-alt) | Desenvolvimento do backend e do sistema IoT. |
| Diego Prates | [@PratesDiego](https://github.com/PratesDiego) | Desenvolvimento do backend. |
| Eduardo Fernandez | [@EduardoFernandezEvangelista](https://github.com/EduardoFernandezEvangelista) | Desenvolvimento do backend e do sistema IoT. |

Orientação: [nome do orientador, se houver].

## 10. Considerações finais

O GreenDay mostra, na prática, como os conhecimentos adquiridos durante o curso podem se transformar em uma solução integrada. O sistema reúne back-end, interfaces web, banco de dados, aplicativo móvel, APIs, dispositivos ESP32 e inteligência artificial em um mesmo fluxo de trabalho, voltado a pequenos e médios negócios agropecuários.

Como todo projeto acadêmico, o GreenDay tem limitações conhecidas. A recuperação de senha exibe o link na própria tela, sem envio por e-mail. O esquema do banco é atualizado pelo Hibernate, e não por migrações versionadas. O aplicativo Flutter depende de o servidor estar acessível, já que exibe as páginas do site. Esses pontos podem ser tratados em evoluções futuras.

Este é um projeto acadêmico, desenvolvido com finalidade educacional, e a GreenDay é uma empresa fictícia.

## 11. Licença e uso

Projeto acadêmico de uso educacional. O código não possui licença de código aberto e não está liberado para uso por terceiros. Para qualquer uso além da consulta, entre em contato com a equipe.
