#include <WiFi.h>
#include <DHT.h>
#include <Wire.h>
#include <WebServer.h>
#include <ArduinoJson.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>

// GREENDAY ESP32
// Firmware completo - API REST e monitoramento

// ================= CONFIGURACAO ======================
// Configure estes valores antes de compilar o firmware.
#include "secrets.h"

// Deve ser idêntico ao GREENDAY_IOT_DEVICE_TOKEN configurado no Spring Boot.
#define API_TOKEN "TOKEN_FICTICIO"

const char* DISPOSITIVO = "Orvalho";
const int DISPOSITIVO_ID = 1;

WebServer servidor(80);

// Compatibilidade ArduinoJson 6 e 7
#if ARDUINOJSON_VERSION_MAJOR >= 7
    #define CRIAR_DOCUMENTO(nome, capacidade) JsonDocument nome
#else
    #define CRIAR_DOCUMENTO(nome, capacidade) StaticJsonDocument<capacidade> nome
#endif

// ================= PINOS =============================
// DHT11
#define DHT_PIN 5
#define DHT_TYPE DHT11

DHT dht(DHT_PIN, DHT_TYPE);

// Sensor capacitivo
#define SOLO_PIN 34

const int VSECO = 2500;
const int VMOLHADO = 1100;

const int LSECO = 30;
const int LUMIDO = 80;

// OLED
#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64

#define OLEDPIN1 18
#define OLEDPIN2 19

Adafruit_SSD1306 display(
    SCREEN_WIDTH,
    SCREEN_HEIGHT,
    &Wire,
    -1
);

// Rele
#define RELAY_PIN 15

// Botoes
#define BOTAO_MODO_PIN 2
#define BOTAO_BOMBA_PIN 4

// ================= VARIAVEIS =========================
// DHT11
float temperaturaAr = NAN;
float umidadeAr = NAN;

bool dhtValido = false;

// Sensor de solo
int vBrutoSolo = 0;
int umidadeSolo = 0;

String estadoSolo = "INICIALIZANDO";

bool sensorSoloFuncionando = false;

// Bomba
String statusBomba = "DESLIGADA";
String modoOperacao = "AUTOMATICO";

bool bombaManualLigada = false;

// Diagnostico
bool oledFuncionando = false;
bool releConfigurado = false;
bool botoesConfigurados = false;

// Estados anteriores
bool wifiConectadoAnterior = false;
bool dhtEstadoAnterior = false;
bool soloEstadoAnterior = false;

// ================= TEMPORIZADORES ====================
unsigned long ultimaLeituraDHT = 0;
unsigned long ultimaLeituraSolo = 0;
unsigned long ultimaAtualizacaoOLED = 0;
unsigned long ultimoLogSensores = 0;
unsigned long ultimaTentativaWiFi = 0;

const unsigned long INTERVALO_DHT = 2000;
const unsigned long INTERVALO_SOLO = 1000;
const unsigned long INTERVALO_OLED = 500;
const unsigned long INTERVALO_LOG = 3000;
const unsigned long INTERVALO_WIFI = 10000;

const unsigned long DEBOUNCE_DELAY = 50;

// ================= CONTROLE DOS BOTOES ===============
struct Botao {
    int pino;
    bool ultimaLeitura;
    bool estadoEstavel;
    unsigned long ultimaMudanca;
};

Botao botaoModo = {
    BOTAO_MODO_PIN,
    HIGH,
    HIGH,
    0
};

Botao botaoBomba = {
    BOTAO_BOMBA_PIN,
    HIGH,
    HIGH,
    0
};

// SISTEMA DE LOG
void logInfo(String mensagem) {
    Serial.print("[INFO] ");
    Serial.println(mensagem);
}

void logOK(String mensagem) {
    Serial.print("[OK] ");
    Serial.println(mensagem);
}

void logErro(String mensagem) {
    Serial.print("[ERRO] ");
    Serial.println(mensagem);
}

void logAviso(String mensagem) {
    Serial.print("[AVISO] ");
    Serial.println(mensagem);
}

void logEvento(String mensagem) {
    Serial.print("[EVENTO] ");
    Serial.println(mensagem);
}

void separador() {
    Serial.println(
        "=================================================="
    );
}

// DIAGNOSTICO E INICIALIZACAO
void diagnosticoInicial() {

    separador();

    Serial.println("       ORVALHO - GREENDAY - ESP32");
    Serial.println("       SISTEMA DE MONITORAMENTO");

    separador();

    logInfo("Inicializando dispositivo...");
    logInfo("Dispositivo: " + String(DISPOSITIVO));
    logInfo("ID: " + String(DISPOSITIVO_ID));

    Serial.print("[INFO] Frequencia CPU: ");
    Serial.print(ESP.getCpuFreqMHz());
    Serial.println(" MHz");

    separador();

    Serial.println("DIAGNOSTICO DOS COMPONENTES");

    // DHT11
    dht.begin();
    logOK("DHT11 inicializado - GPIO 5");

    // Sensor de solo
    analogReadResolution(12);
    analogSetPinAttenuation(SOLO_PIN, ADC_11db);

    logOK("Sensor de solo configurado - GPIO 34");

    // OLED
    Wire.begin(OLEDPIN1, OLEDPIN2);

    oledFuncionando = display.begin(
        SSD1306_SWITCHCAPVCC,
        0x3C
    );

    if (oledFuncionando) {

        logOK("OLED SSD1306 encontrado - endereco 0x3C");

        display.clearDisplay();
        display.setTextColor(SSD1306_WHITE);
        display.setTextSize(1);
        display.setCursor(0, 0);

        display.println("Orvalho - GreenDay");
        display.println("Inicializando...");

        display.display();

    } else {

        logErro("OLED nao encontrado - endereco 0x3C");
    }

    // Rele
    pinMode(RELAY_PIN, OUTPUT);
    digitalWrite(RELAY_PIN, HIGH);

    releConfigurado = true;

    logOK("Rele configurado - GPIO 15");

    // Botoes
    pinMode(BOTAO_MODO_PIN, INPUT_PULLUP);
    pinMode(BOTAO_BOMBA_PIN, INPUT_PULLUP);

    botaoModo.ultimaLeitura = digitalRead(BOTAO_MODO_PIN);
    botaoModo.estadoEstavel = botaoModo.ultimaLeitura;

    botaoBomba.ultimaLeitura = digitalRead(BOTAO_BOMBA_PIN);
    botaoBomba.estadoEstavel = botaoBomba.ultimaLeitura;

    botoesConfigurados = true;

    logOK("Botao de modo configurado - GPIO 2");
    logOK("Botao da bomba configurado - GPIO 4");

    separador();
}

// CONTROLE DA BOMBA
void definirBomba(bool ligar) {

    String novoStatus = ligar ? "LIGADA" : "DESLIGADA";

    if (statusBomba == novoStatus) {
        return;
    }

    // Rele ativo em nivel LOW
    digitalWrite(RELAY_PIN, ligar ? LOW : HIGH);

    statusBomba = novoStatus;

    logEvento("Bomba alterada para: " + statusBomba);
}

void bombaController() {
    if (modoOperacao == "AUTOMATICO") {
        if (!sensorSoloFuncionando) {
            definirBomba(false);
        } else if (umidadeSolo <= LSECO) {
            definirBomba(true);
        } else if (umidadeSolo >= LUMIDO) {
            definirBomba(false);
        }
        // Entre LSECO e LUMIDO, preserva o estado anterior (histerese).
    } else {
        definirBomba(bombaManualLigada);
    }
}

// CONTROLE DOS BOTOES COM DEBOUNCE
bool botaoPressionado(Botao &botao) {

    bool leitura = digitalRead(botao.pino);

    if (leitura != botao.ultimaLeitura) {

        botao.ultimaMudanca = millis();
        botao.ultimaLeitura = leitura;
    }

    if (
        millis() - botao.ultimaMudanca >= DEBOUNCE_DELAY &&
        leitura != botao.estadoEstavel
    ) {

        botao.estadoEstavel = leitura;

        if (botao.estadoEstavel == LOW) {
            return true;
        }
    }

    return false;
}

void botaoModoController() {

    if (!botaoPressionado(botaoModo)) {
        return;
    }

    if (modoOperacao == "AUTOMATICO") {
        modoOperacao = "MANUAL";
    } else {
        modoOperacao = "AUTOMATICO";
    }

    bombaManualLigada = false;

    definirBomba(false);

    logEvento("Modo alterado para: " + modoOperacao);
}

void botaoBombaController() {

    if (!botaoPressionado(botaoBomba)) {
        return;
    }

    if (modoOperacao != "MANUAL") {

        logAviso("Botao da bomba ignorado: modo automatico");

        return;
    }

    bombaManualLigada = !bombaManualLigada;

    definirBomba(bombaManualLigada);

    logEvento("Acionamento manual da bomba");
}

// LEITURA DO DHT11
void DHTtemperatura() {

    if (millis() - ultimaLeituraDHT < INTERVALO_DHT) {
        return;
    }

    ultimaLeituraDHT = millis();

    float novaTemperatura = dht.readTemperature();
    float novaUmidade = dht.readHumidity();

    bool leituraValida =
        !isnan(novaTemperatura) &&
        !isnan(novaUmidade);

    if (!leituraValida) {

        dhtValido = false;

        if (dhtEstadoAnterior != dhtValido) {
            logErro("Falha na leitura do DHT11");
        }

        dhtEstadoAnterior = dhtValido;

        return;
    }

    temperaturaAr = novaTemperatura;
    umidadeAr = novaUmidade;

    dhtValido = true;

    if (dhtEstadoAnterior != dhtValido) {
        logOK("DHT11 funcionando corretamente");
    }

    dhtEstadoAnterior = dhtValido;
}

// LEITURA DO SENSOR DE SOLO
void lerUmidadeSolo() {

    if (millis() - ultimaLeituraSolo < INTERVALO_SOLO) {
        return;
    }

    ultimaLeituraSolo = millis();

    long soma = 0;

    const int AMOSTRAS = 10;

    for (int i = 0; i < AMOSTRAS; i++) {

        soma += analogRead(SOLO_PIN);

        delayMicroseconds(500);
    }

    vBrutoSolo = soma / AMOSTRAS;

    sensorSoloFuncionando =
        vBrutoSolo > 0 &&
        vBrutoSolo < 4095;

    if (!sensorSoloFuncionando) {

        estadoSolo = "ERRO";

        if (soloEstadoAnterior != sensorSoloFuncionando) {
            logErro("Leitura invalida do sensor de solo");
        }

        soloEstadoAnterior = sensorSoloFuncionando;

        return;
    }

    // Conversao: seco = 0%, molhado = 100%
    umidadeSolo = map(
        vBrutoSolo,
        VSECO,
        VMOLHADO,
        0,
        100
    );

    umidadeSolo = constrain(umidadeSolo, 0, 100);

    if (umidadeSolo <= LSECO) {
        estadoSolo = "SECO";
    } else if (umidadeSolo >= LUMIDO) {
        estadoSolo = "UMIDO";
    } else {
        estadoSolo = "IDEAL";
    }

    if (soloEstadoAnterior != sensorSoloFuncionando) {
        logOK("Sensor de solo funcionando");
    }

    soloEstadoAnterior = sensorSoloFuncionando;
}

// CONEXAO E MONITORAMENTO WIFI
void imprimirDadosWiFi() {

    if (WiFi.status() != WL_CONNECTED) {
        return;
    }

    Serial.println();
    Serial.println("INFORMACOES DA REDE");

    Serial.print("[WIFI] SSID: ");
    Serial.println(WiFi.SSID());

    Serial.print("[WIFI] IP: ");
    Serial.println(WiFi.localIP());

    Serial.print("[WIFI] Gateway: ");
    Serial.println(WiFi.gatewayIP());

    Serial.print("[WIFI] Mascara: ");
    Serial.println(WiFi.subnetMask());

    Serial.print("[WIFI] RSSI: ");
    Serial.print(WiFi.RSSI());
    Serial.println(" dBm");

    Serial.println();
}

void conectarWifi() {

    Serial.println();
    separador();

    Serial.println("CONEXAO WIFI");

    Serial.print("[WIFI] SSID: ");
    Serial.println(WIFI_SSID);

    Serial.print("[WIFI] Conectando");

    WiFi.mode(WIFI_STA);
    WiFi.setAutoReconnect(true);

    WiFi.begin(WIFI_SSID, WIFI_SENHA);

    unsigned long inicio = millis();

    while (
        WiFi.status() != WL_CONNECTED &&
        millis() - inicio < 10000
    ) {

        delay(500);
        Serial.print(".");
    }

    Serial.println();

    if (WiFi.status() == WL_CONNECTED) {

        logOK("Wi-Fi conectado!");

        imprimirDadosWiFi();

    } else {

        logErro("Falha na conexao Wi-Fi");

        logAviso("Nova tentativa em 10 segundos");
    }

    wifiConectadoAnterior =
        WiFi.status() == WL_CONNECTED;

    ultimaTentativaWiFi = millis();

    separador();
}

void manterWifi() {

    bool conectado =
        WiFi.status() == WL_CONNECTED;

    if (wifiConectadoAnterior && !conectado) {

        logErro("Conexao Wi-Fi perdida!");
        logAviso("Tentando reconectar...");
    }

    if (!wifiConectadoAnterior && conectado) {

        logOK("Wi-Fi reconectado!");

        imprimirDadosWiFi();
    }

    wifiConectadoAnterior = conectado;

    if (
        !conectado &&
        millis() - ultimaTentativaWiFi >= INTERVALO_WIFI
    ) {

        ultimaTentativaWiFi = millis();

        logInfo("Tentando reconectar ao Wi-Fi...");

        WiFi.reconnect();
    }
}

// DISPLAY OLED
// Layout organizado em blocos: identificacao, rede, operacao e sensores.
void displayOLED() {

    if (!oledFuncionando) {
        return;
    }

    if (millis() - ultimaAtualizacaoOLED < INTERVALO_OLED) {
        return;
    }

    ultimaAtualizacaoOLED = millis();

    bool wifiOnline =
        WiFi.status() == WL_CONNECTED;

    display.clearDisplay();

    display.setTextColor(SSD1306_WHITE);
    display.setTextSize(1);

    // Cabecalho
    display.setCursor(0, 0);
    display.print("Orvalho - GreenDay");

    // Endereco de rede (o mesmo que aparece no site)
    display.setCursor(0, 10);
    display.print("Rede: ");

    if (wifiOnline) {
        display.print(WiFi.localIP());
    } else {
        display.print("desconectada");
    }

    display.drawLine(0, 20, 127, 20, SSD1306_WHITE);

    // Modo e bomba em destaque
    display.setCursor(0, 25);
    display.print("Modo:  ");
    display.print(
        modoOperacao == "MANUAL" ? "MANUAL" : "AUTOMATICO"
    );

    display.setCursor(0, 35);
    display.print("Bomba: ");
    display.print(
        statusBomba == "LIGADA" ? "LIGADA" : "DESLIGADA"
    );

    display.drawLine(0, 45, 127, 45, SSD1306_WHITE);

    // Sensores em duas linhas curtas
    display.setCursor(0, 49);
    display.print("T:");

    if (dhtValido) {
        display.print(temperaturaAr, 1);
        display.print("C");
    } else {
        display.print("--");
    }

    display.print("  Ar:");

    if (dhtValido) {
        display.print(umidadeAr, 0);
        display.print("%");
    } else {
        display.print("--");
    }

    display.setCursor(0, 57);
    display.print("Solo:");

    if (sensorSoloFuncionando) {
        display.print(umidadeSolo);
        display.print("% ");

        if (estadoSolo == "IDEAL") {
            display.print("IDEAL");
        } else if (estadoSolo == "SECO") {
            display.print("SECO");
        } else if (estadoSolo == "UMIDO") {
            display.print("UMIDO");
        } else {
            display.print("ERRO");
        }
    } else {
        display.print("sem leitura");
    }

    display.display();
}

// MONITORAMENTO SERIAL
void monitoramentoSerial() {

    if (millis() - ultimoLogSensores < INTERVALO_LOG) {
        return;
    }

    ultimoLogSensores = millis();

    Serial.println();
    Serial.println("--------------- MONITORAMENTO ---------------");

    Serial.print("[TEMP] ");

    if (dhtValido) {
        Serial.print(temperaturaAr, 1);
        Serial.println(" C");
    } else {
        Serial.println("INDISPONIVEL");
    }

    Serial.print("[AR] ");

    if (dhtValido) {
        Serial.print(umidadeAr, 1);
        Serial.println("%");
    } else {
        Serial.println("INDISPONIVEL");
    }

    Serial.print("[SOLO] Bruto: ");
    Serial.println(vBrutoSolo);

    Serial.print("[SOLO] Umidade: ");

    if (sensorSoloFuncionando) {
        Serial.print(umidadeSolo);
        Serial.println("%");
    } else {
        Serial.println("ERRO");
    }

    Serial.print("[SOLO] Estado: ");
    Serial.println(estadoSolo);

    Serial.print("[BOMBA] ");
    Serial.println(statusBomba);

    Serial.print("[MODO] ");
    Serial.println(modoOperacao);

    Serial.print("[WIFI] ");

    if (WiFi.status() == WL_CONNECTED) {
        Serial.print("CONECTADO | ");
        Serial.println(WiFi.localIP());
    } else {
        Serial.println("DESCONECTADO");
    }

    Serial.println("---------------------------------------------");
}

// CONSTRUCAO DO JSON
template <typename T>
void preencherJSON(T &json) {

    bool wifiOnline =
        WiFi.status() == WL_CONNECTED;

    // Identificacao
    json["dispositivo"] = DISPOSITIVO;
    json["id"] = DISPOSITIVO_ID;
    json["online"] = wifiOnline;

    json["ip"] = wifiOnline
        ? WiFi.localIP().toString()
        : "0.0.0.0";

    // Dados originais
    if (dhtValido) {
        json["temperatura"] = temperaturaAr;
        json["umidadeAr"] = umidadeAr;
    } else {
        json["temperatura"] = nullptr;
        json["umidadeAr"] = nullptr;
    }

    json["dht11"]["funcionando"] = dhtValido;

    json["umidadeSolo"] = umidadeSolo;
    json["valorBrutoSolo"] = vBrutoSolo;
    json["estadoSolo"] = estadoSolo;

    json["bombaLigada"] = statusBomba == "LIGADA";
    json["statusBomba"] = statusBomba;
    json["modoOperacao"] = modoOperacao;

    // Rede
    json["rede"]["conectado"] = wifiOnline;

    json["rede"]["ssid"] =
        wifiOnline ? WiFi.SSID() : "";

    json["rede"]["ip"] = wifiOnline
        ? WiFi.localIP().toString()
        : "0.0.0.0";

    json["rede"]["gateway"] = wifiOnline
        ? WiFi.gatewayIP().toString()
        : "0.0.0.0";

    json["rede"]["mascara"] = wifiOnline
        ? WiFi.subnetMask().toString()
        : "0.0.0.0";

    json["rede"]["rssi"] =
        wifiOnline ? WiFi.RSSI() : 0;

    // Sensores
    if (dhtValido) {
        json["sensores"]["temperatura"] = temperaturaAr;
        json["sensores"]["umidadeAr"] = umidadeAr;
    } else {
        json["sensores"]["temperatura"] = nullptr;
        json["sensores"]["umidadeAr"] = nullptr;
    }

    json["sensores"]["dht11"]["funcionando"] = dhtValido;

    json["sensores"]["umidadeSolo"] = umidadeSolo;
    json["sensores"]["valorBrutoSolo"] = vBrutoSolo;
    json["sensores"]["estadoSolo"] = estadoSolo;

    // Bomba
    json["bomba"]["ligada"] = statusBomba == "LIGADA";
    json["bomba"]["status"] = statusBomba;
    json["bomba"]["modoOperacao"] = modoOperacao;

    // Diagnostico
    json["diagnostico"]["wifi"] = wifiOnline;
    json["diagnostico"]["dht11"] = dhtValido;

    json["diagnostico"]["sensorSolo"] =
        sensorSoloFuncionando;

    json["diagnostico"]["oled"] =
        oledFuncionando;

    json["diagnostico"]["releConfigurado"] =
        releConfigurado;

    json["diagnostico"]["botoesConfigurados"] =
        botoesConfigurados;
}

// RESPOSTAS HTTP
template <typename T>
void enviarJSON(T &json, int codigo = 200) {

    String resposta;

    serializeJson(json, resposta);

    servidor.sendHeader(
        "Cache-Control",
        "no-store"
    );

    servidor.send(
        codigo,
        "application/json; charset=utf-8",
        resposta
    );
}

bool autorizarRequisicao() {
    if (servidor.header("X-GreenDay-Device-Key") == String(API_TOKEN)) return true;
    CRIAR_DOCUMENTO(json, 128);
    json["erro"] = "Dispositivo não autorizado";
    enviarJSON(json, 401);
    return false;
}

void logRequisicao(String metodo, String rota) {

    Serial.print("[HTTP] ");
    Serial.print(metodo);
    Serial.print(" ");
    Serial.println(rota);

    Serial.println("[HTTP] Status: 200 OK");
}

// ENDPOINT: DADOS COMPLETOS
// GET /api/esp32/dados
void apiDados() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/dados");

    CRIAR_DOCUMENTO(json, 2048);

    preencherJSON(json);

    enviarJSON(json);
}

// ENDPOINT: STATUS
// GET /api/esp32/status
void apiStatus() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/status");

    CRIAR_DOCUMENTO(json, 384);

    bool conectado = WiFi.status() == WL_CONNECTED;

    json["dispositivo"] = DISPOSITIVO;
    json["id"] = DISPOSITIVO_ID;
    json["online"] = conectado;

    json["ip"] = conectado
        ? WiFi.localIP().toString()
        : "0.0.0.0";

    json["modoOperacao"] = modoOperacao;
    json["statusBomba"] = statusBomba;

    enviarJSON(json);
}

// ENDPOINT: REDE
// GET /api/esp32/rede
void apiRede() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/rede");

    CRIAR_DOCUMENTO(json, 512);

    bool conectado = WiFi.status() == WL_CONNECTED;

    json["conectado"] = conectado;

    json["ssid"] = conectado ? WiFi.SSID() : "";

    json["ip"] = conectado
        ? WiFi.localIP().toString()
        : "0.0.0.0";

    json["gateway"] = conectado
        ? WiFi.gatewayIP().toString()
        : "0.0.0.0";

    json["mascara"] = conectado
        ? WiFi.subnetMask().toString()
        : "0.0.0.0";

    json["rssi"] = conectado ? WiFi.RSSI() : 0;

    enviarJSON(json);
}

// ENDPOINT: SENSORES
// GET /api/esp32/sensores
void apiSensores() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/sensores");

    CRIAR_DOCUMENTO(json, 512);

    if (dhtValido) {
        json["temperatura"] = temperaturaAr;
        json["umidadeAr"] = umidadeAr;
    } else {
        json["temperatura"] = nullptr;
        json["umidadeAr"] = nullptr;
    }

    json["dht11"]["funcionando"] = dhtValido;

    json["umidadeSolo"] = umidadeSolo;
    json["valorBrutoSolo"] = vBrutoSolo;
    json["estadoSolo"] = estadoSolo;

    json["sensorSoloFuncionando"] =
        sensorSoloFuncionando;

    enviarJSON(json);
}

// ENDPOINT: BOMBA
// GET /api/esp32/bomba
void apiBomba() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/bomba");

    CRIAR_DOCUMENTO(json, 256);

    json["ligada"] = statusBomba == "LIGADA";
    json["status"] = statusBomba;
    json["modoOperacao"] = modoOperacao;

    enviarJSON(json);
}

// ENDPOINT: DIAGNOSTICO
// GET /api/esp32/diagnostico
void apiDiagnostico() {
    if (!autorizarRequisicao()) return;

    logRequisicao("GET", "/api/esp32/diagnostico");

    CRIAR_DOCUMENTO(json, 384);

    json["wifi"] = WiFi.status() == WL_CONNECTED;
    json["dht11"] = dhtValido;
    json["sensorSolo"] = sensorSoloFuncionando;
    json["oled"] = oledFuncionando;

    json["releConfigurado"] = releConfigurado;
    json["botoesConfigurados"] = botoesConfigurados;

    enviarJSON(json);
}

// ENDPOINT: ALTERAR MODO
// POST /api/esp32/modo?valor=MANUAL|AUTOMATICO
void apiModo() {
    if (!autorizarRequisicao()) return;

    logRequisicao("POST", "/api/esp32/modo");

    String valor = servidor.arg("valor");
    valor.trim();
    valor.toUpperCase();

    if (valor == "MANUAL") {
        modoOperacao = "MANUAL";
    } else if (valor == "AUTOMATICO" || valor == "AUTO") {
        modoOperacao = "AUTOMATICO";
    } else {
        // Sem valor valido, apenas alterna o modo atual.
        modoOperacao =
            modoOperacao == "AUTOMATICO" ? "MANUAL" : "AUTOMATICO";
    }

    bombaManualLigada = false;
    definirBomba(false);

    logEvento("Modo remoto alterado para: " + modoOperacao);

    CRIAR_DOCUMENTO(json, 384);

    json["dispositivo"] = DISPOSITIVO;
    json["online"] = WiFi.status() == WL_CONNECTED;
    json["modoOperacao"] = modoOperacao;
    json["statusBomba"] = statusBomba;
    json["bombaLigada"] = statusBomba == "LIGADA";
    json["aceito"] = true;
    json["mensagem"] = "Modo alterado para " + modoOperacao + ".";

    enviarJSON(json);
}

// ENDPOINT: ACIONAR BOMBA
// POST /api/esp32/bomba?valor=LIGAR|DESLIGAR
void apiControleBomba() {
    if (!autorizarRequisicao()) return;

    logRequisicao("POST", "/api/esp32/bomba");

    String valor = servidor.arg("valor");
    valor.trim();
    valor.toUpperCase();

    bool aceito = true;
    String mensagem;

    if (modoOperacao != "MANUAL") {

        aceito = false;
        mensagem = "Ative o modo manual para controlar a bomba.";

        logAviso("Comando remoto da bomba ignorado: modo automatico");

    } else {

        bool ligar;

        if (
            valor == "LIGAR" ||
            valor == "ON" ||
            valor == "1" ||
            valor == "LIGADA"
        ) {
            ligar = true;
        } else if (
            valor == "DESLIGAR" ||
            valor == "OFF" ||
            valor == "0" ||
            valor == "DESLIGADA"
        ) {
            ligar = false;
        } else {
            ligar = !bombaManualLigada;
        }

        bombaManualLigada = ligar;
        definirBomba(ligar);

        mensagem = "Bomba " + statusBomba + ".";

        logEvento("Bomba acionada remotamente");
    }

    CRIAR_DOCUMENTO(json, 384);

    json["dispositivo"] = DISPOSITIVO;
    json["online"] = WiFi.status() == WL_CONNECTED;
    json["modoOperacao"] = modoOperacao;
    json["statusBomba"] = statusBomba;
    json["bombaLigada"] = statusBomba == "LIGADA";
    json["aceito"] = aceito;
    json["mensagem"] = mensagem;

    enviarJSON(json);
}

// CONFIGURACAO DAS ROTAS
void configurarRotas() {

    Serial.println();
    separador();

    Serial.println("CONFIGURANDO API REST");

    servidor.on(
        "/api/esp32/dados",
        HTTP_GET,
        apiDados
    );

    servidor.on(
        "/api/esp32/status",
        HTTP_GET,
        apiStatus
    );

    servidor.on(
        "/api/esp32/rede",
        HTTP_GET,
        apiRede
    );

    servidor.on(
        "/api/esp32/sensores",
        HTTP_GET,
        apiSensores
    );

    servidor.on(
        "/api/esp32/bomba",
        HTTP_GET,
        apiBomba
    );

    servidor.on(
        "/api/esp32/diagnostico",
        HTTP_GET,
        apiDiagnostico
    );

    // Rotas de controle remoto
    servidor.on(
        "/api/esp32/modo",
        HTTP_POST,
        apiModo
    );

    servidor.on(
        "/api/esp32/bomba",
        HTTP_POST,
        apiControleBomba
    );

    // CORS preflight
    servidor.onNotFound([]() {

        logAviso(
            "Rota inexistente: " + servidor.uri()
        );

        CRIAR_DOCUMENTO(json, 128);

        json["erro"] = "Rota nao encontrada";
        json["codigo"] = 404;

        enviarJSON(json, 404);
    });

    const char* cabecalhosPermitidos[] = {"X-GreenDay-Device-Key"};
    servidor.collectHeaders(cabecalhosPermitidos, 1);
    servidor.begin();

    logOK("Servidor HTTP iniciado na porta 80");

    Serial.println();
    Serial.println("ENDPOINTS DISPONIVEIS");

    Serial.println("GET /api/esp32/dados");
    Serial.println("GET /api/esp32/status");
    Serial.println("GET /api/esp32/rede");
    Serial.println("GET /api/esp32/sensores");
    Serial.println("GET /api/esp32/bomba");
    Serial.println("GET /api/esp32/diagnostico");
    Serial.println("POST /api/esp32/modo?valor=MANUAL|AUTOMATICO");
    Serial.println("POST /api/esp32/bomba?valor=LIGAR|DESLIGAR");

    separador();

    if (WiFi.status() == WL_CONNECTED) {

        Serial.println("API DISPONIVEL EM:");

        Serial.print("http://");
        Serial.print(WiFi.localIP());
        Serial.println("/api/esp32/dados");
    }

    separador();
}

// SETUP
void setup() {

    Serial.begin(9600);
    delay(500);

    diagnosticoInicial();
    conectarWifi();
    configurarRotas();

    logOK("GreenDay inicializado!");
    logInfo("Iniciando monitoramento dos sensores...");
}

// LOOP PRINCIPAL
void loop() {

    // Wi-Fi
    manterWifi();

    // Servidor HTTP
    servidor.handleClient();

    // Botoes
    botaoModoController();
    botaoBombaController();

    // Sensores
    DHTtemperatura();
    lerUmidadeSolo();

    // Controle automatico/manual
    bombaController();

    // Display
    displayOLED();

    // Monitor Serial
    monitoramentoSerial();
}