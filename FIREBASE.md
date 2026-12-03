# Autenticação no Dracma

## Antes do Firebase Console

Sem `app/google-services.json`, `assembleDebug` gera uma versão identificada na tela de login como demonstração local. Ela usa as credenciais PBKDF2 do dispositivo. O plugin Google Services é aplicado quando o arquivo existe ou quando se informa `-PdracmaFirebase=true`. Nesse segundo caso, o build falha se faltar o arquivo. Builds release exigem a configuração. Quando o build usa Firebase, problemas de configuração ou autenticação mantêm o acesso bloqueado.

O projeto usa Google Services 4.4.3, Firebase Auth 24.0.1 e a integração de Tasks com corrotinas 1.8.1. Com um único SDK Firebase, a versão explícita permite manter a versão da aula. Navegação Compose 2.8.4 e Lifecycle ViewModel Compose 2.8.7 usam as versões que já estavam no projeto.

## Configuração após a revisão

1. No Firebase Console, crie ou selecione um projeto e registre um app Android com o pacote `com.example.dracma`.
2. Baixe o `google-services.json` desse app e salve em `app/google-services.json`. Esse caminho é ignorado pelo Git.
3. Em **Authentication > Método de login**, habilite **E-mail/senha**. Mantenha desativado o login por link de e-mail. Em **Configurações de autenticação > Política de senha**, defina o mínimo de oito caracteres para aplicar a mesma regra no serviço. Em **Authentication > Modelos**, confira os modelos de verificação e redefinição. O app solicita mensagens em português do Brasil.
4. Sincronize o Gradle no Android Studio e rode `gradlew.bat -PdracmaFirebase=true assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest`.
5. Em um emulador ou aparelho de testes autorizado, use um e-mail ao qual você tenha acesso. Teste cadastro, verificação, entrada, reabertura do app, redefinição, saída e conclusão de perfil. Para testar uma migração, use o mesmo dispositivo onde o perfil local existe.

- [Configuração Android](https://firebase.google.com/docs/android/setup?hl=pt-br)
- [Login com e-mail e senha](https://firebase.google.com/docs/auth/android/password-auth?hl=pt-br)
- [Gerenciamento de usuários](https://firebase.google.com/docs/auth/android/manage-users?hl=pt-br)

## Sessão e perfil

O Firebase guarda a sessão. Antes de restaurá-la, o app atualiza o usuário e solicita um token novo. O mesmo ocorre quando o app volta ao primeiro plano. A Home exige um e-mail verificado e um perfil encontrado pelo UID no Room. Se a verificação da sessão falhar por falta de rede, a tela oferece nova tentativa e saída. Na saída, a conta, pedidos e conversas em memória são limpos, e o grafo de navegação da conta é descartado.

O cadastro valida o formulário antes de criar a conta Firebase. Usuário, endereço, papel e categorias são gravados juntos em uma transação Room. Se a gravação falhar ou o app for fechado entre as duas etapas, entre novamente na mesma conta Firebase, verifique o e-mail e complete o perfil. O índice exclusivo no UID impede duplicatas. O índice de e-mail impede que o novo cadastro sobrescreva um perfil local existente.

## Migração individual de contas

- Se o perfil já existe no dispositivo e você ainda precisa criar a conta Firebase, escolha **Migrar conta local**, informe o e-mail do perfil, a senha antiga e uma nova senha com pelo menos oito caracteres.
- Se a conta Firebase já existe com o mesmo e-mail, entre normalmente. Use o botão **Enviar link de verificação** somente para um endereço que você controla.
- Em **Complete seu cadastro**, escolha **Vincular perfil local existente** e confirme a senha antiga. O app confere a credencial PBKDF2 no dispositivo e a sessão Firebase com o e-mail verificado antes de gravar o vínculo. O UID é associado ao ID inteiro original, preservando histórico, saldo e relacionamentos.
- Um perfil vinculado passa a exigir login Firebase. As contas de demonstração mantêm seus registros e ficam disponíveis para login local no build de desenvolvimento sem Firebase. Seus endereços são excluídos das operações Firebase.

A versão 3 do Room adiciona a coluna opcional `usuarios.firebaseUid` e um índice único. A cadeia de migrações 1 → 2 → 3 preserva as onze tabelas e as referências de fotos e imagens.

Em instalações antigas, `filesDir/dracma.json` pode conter senhas em texto puro. A importação legada e o arquivo PBKDF2 em `noBackupFilesDir/credenciais-locais.json` continuam disponíveis para a transição. Antes de remover o JSON legado em uma etapa futura, confirme a importação e as referências no banco, inventarie as contas reais que precisam migrar e valide a migração dessas contas com seus titulares. Defina a remoção do arquivo e de eventuais backups somente após essa conferência, sem copiar senhas. O arquivo PBKDF2 continua necessário enquanto houver perfis a migrar.
