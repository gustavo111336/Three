# Três da Manhã na Mãe (3AM) — Terror Psicológico 3D & Sobrevivência

<p align="center">
  <b>Um jogo de terror analógico em primeira pessoa (3D) desenvolvido em Kotlin e Jetpack Compose para Android.</b>
</p>

---

## 📺 Sobre o Jogo
Você acorda às **03:00 da manhã** em uma casa sombria onde a família inteira (Mãe, Pai, Vovô, Vovó, Irmã e o temido Enzo) está vagando. Seu objetivo é sobreviver a **10 Noites** com objetivos únicos, gerenciar sua bateria, fome, sede, sanidade e escapar do temido chinelo voador.

---

## 🎮 Principais Funcionalidades & Mecânicas

- **Motor 3D em Primeira Pessoa**: Movimentação fluida em 12 cômodos da casa, minimapa analógico VHS e interações imersivas.
- **10 Noites com Objetivos Únicos**: Desde assaltar a geladeira na Noite 1 até desvendar segredos paranormais nas noites finais.
- **Vídeo Jumpscares & Terror Psicológico**: Cutscenes em vídeo VHS de alta tensão e sistema de sanidade dinâmico.
- **Paralisia do Sono (Noite 3+)**: Ao retornar ao seu Quarto, chance de sofrer paralisia por 20 segundos vendo alucinações aterrorizantes.
- **Olhos com Asas & Olhos por Todo Lugar**: Efeitos visuais imersivos de alucinação quando sua sanidade está baixa.
- **Minigame do Enzo (Estátua)**: A cada 60 segundos reais, o Enzo aparece no centro da tela — você tem 2 segundos exatos para ficar completamente imóvel (sem andar e sem girar a câmera) ou perde sanidade.
- **Sede e Fome**: Gerencie a barra de fome e sacie a sede bebendo água na pia da cozinha.
- **Recuperação de Sanidade na TV**: Assista à estática e desenhos na Smart TV da sala para acalmar a mente alucinada quando a sanidade estiver baixa.
- **Multiplayer Online (Firebase Firestore) & LAN Wi-Fi**: Crie salas na nuvem com código de 4 dígitos ou jogue na mesma rede Wi-Fi com amigos, podendo resgatar aliados caídos, doar bateria, lanche e balas.
- **Contas Locais ou Google Sign-In**: Crie seu perfil com usuário e senha locais sem precisar de contas externas, ou use o Google Sign-In via Credential Manager.

---

## 🤖 Compilação Automática (CI/CD com GitHub Actions)
Este repositório possui um workflow do **GitHub Actions** (`.github/workflows/build-release.yml`) configurado para:
1. Compilar o projeto automaticamente a cada `git push`.
2. Assinar e gerar o APK de debug/release.
3. Publicar automaticamente uma **GitHub Release** contendo o APK pronto para instalação no Android.

### Como configurar o Firebase para o APK no GitHub:
1. No [Firebase Console](https://console.firebase.google.com/), crie um projeto e adicione um app Android (`com.aistudio.threeoclock.rbtxyz`).
2. Cadastre o SHA-1 de debug: `65:81:56:A3:FE:E0:85:29:97:45:DA:64:33:E5:9F:D1:EA:EB:06:1F`.
3. Baixe o `google-services.json`.
4. No seu repositório do GitHub, vá em **Settings > Secrets and variables > Actions > New repository secret**, crie um secret chamado `GOOGLE_SERVICES_JSON` e cole o conteúdo do arquivo.
5. Crie um banco de dados no **Cloud Firestore** no modo gratuito `(default)` e cole as regras do arquivo `firestore.rules`.

---

## 🛠️ Tecnologias Utilizadas
- **Linguagem**: Kotlin (100%)
- **Interface**: Jetpack Compose & Material Design 3 (M3)
- **Banco de Dados & Auth**: Firebase Firestore & Firebase Auth (Credential Manager)
- **Vídeo & Ádio**: Media3 ExoPlayer & ToneGenerator
- **Testes**: JUnit & Robolectric
