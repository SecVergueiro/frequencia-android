# Frequência

App Android para acompanhar faltas por disciplina na faculdade. A cada aula da grade, o app pergunta "fui ou faltei", soma as faltas pela regra de cada disciplina e mostra o saldo de cada uma.

Fiz para uma pessoa que usa no dia a dia: o app está instalado e em uso num celular real. A grade que vem pré-carregada neste repositório é de exemplo.

## O que ele faz

- Monta as aulas esperadas a partir da grade semanal (disciplina, dia e horário) e do período do semestre.
- Pergunta "fui ou faltei" para cada aula que já passou e guarda o histórico.
- Calcula as faltas por disciplina com a regra dela: limite de faltas, quantas faltas uma ausência soma e saldo inicial.
- Mostra a taxa de presença junto com as faltas, porque a faculdade cobra frequência mínima em porcentagem.
- Lembretes diários em horários configuráveis, que sobrevivem a reinício do celular e mudança de fuso.
- Tudo offline: os dados ficam no aparelho.

## Arquitetura

```
app/src/main/java/app/frequencia/tracker/
├── data/            Room (banco), DataStore (preferências) e o repositório
├── domain/          regras puras: geração das aulas e cálculo de faltas
├── ui/              telas em Jetpack Compose e o ViewModel
├── notifications/   lembretes com WorkManager
└── AppContainer.kt  injeção de dependência feita à mão
```

- **Camadas separadas.** A UI só conversa com o ViewModel; o ViewModel lê e grava pelo repositório; as regras de faltas ficam em `domain/`, sem dependência de Android, e são testadas na JVM.
- **Injeção de dependência manual.** São dois objetos (banco e preferências). Um framework de injeção traria geração de código e tempo de build sem tirar complexidade real nesse tamanho.
- **Identificadores estáveis.** Cada horário tem um id legível e fixo, então reinstalar ou reconciliar a grade reencontra o mesmo horário sem depender do nome da disciplina.
- **Chave de release desde a primeira instalação.** O Android recusa atualizar um app assinado com outra chave, e desinstalar apaga o banco com todo o histórico de faltas. Por isso o primeiro APK entregue já saiu assinado com a chave de produção, que fica fora do repositório.

## Stack

Kotlin, Jetpack Compose (Material 3), Room, DataStore, WorkManager, Coroutines e Flow. `minSdk 26`, `targetSdk 37`.

## Testes

- 32 testes de unidade na JVM, para a geração das aulas, o cálculo de faltas e o agendamento dos lembretes.
- 91 testes instrumentados, para as telas em Compose e a persistência no Room.

```bash
./gradlew testDebugUnitTest            # testes de unidade
./gradlew connectedDebugAndroidTest    # testes instrumentados (emulador ou aparelho conectado)
./gradlew assembleDebug                # APK de debug
```

Requer JDK 17 e o Android SDK 37. Sem o arquivo `keystore.properties`, o build de release sai sem assinatura em vez de quebrar.
