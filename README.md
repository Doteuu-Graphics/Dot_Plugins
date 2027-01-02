# 도트 플러그인 (Dot Plugins)

도트 그래픽스의 공식 마인크래프트 모드와 플러그인을 모아 두는 곳입니다. 직접 내려받아 써도 되고,
[도트 퍼블리셔](https://github.com/Doteuu-Graphics/Doteuu_Publisher) 같은 도트 프로그램은 [`index.json`](index.json)을 읽어 알맞은 파일을 찾습니다.

| 이름 | 하는 일 | 게임 버전 | 상태 |
| --- | --- | --- | --- |
| [도트 챗 (Dot Chat)](#도트-챗) | 한글 입력, 플레이어 얼굴, 부드러운 움직임, 탭, 옮길 수 있는 채팅창 | 1.21.1 | [0.1.1 내려받기](https://github.com/Doteuu-Graphics/Dot_Plugins/releases/tag/dot-chat-v0.1.1) |
| [도트 점검 (Dot Maintenance)](#도트-점검) | 점검 전에 화면 가운데에 미리 알리고, 점검하는 동안 정한 사람만 들어오게 하기 | 1.21.1 (Fabric) | [0.1.1 내려받기](https://github.com/Doteuu-Graphics/Dot_Plugins/releases/tag/dot-maintenance-v0.1.1) |
| [도트 메일 (Dot Mail)](#도트-메일) | 접속해 있지 않은 사람에게도 아이템을 넣은 메일 보내기 | 1.21.1 (Fabric) | [0.1.2 내려받기](https://github.com/Doteuu-Graphics/Dot_Plugins/releases/tag/dot-mail-v0.1.2) |
| [도트 번역 (Dot Translate)](#도트-번역) | 데이터 팩과 구조물에 적힌 이름·표지판·책을 화면에서 번역해 보여 주기 | 1.21.1 (Fabric) | [0.1.1 내려받기](https://github.com/Doteuu-Graphics/Dot_Plugins/releases/tag/dot-translate-v0.1.1) |

---

## 도트 챗

![탭이 있는 채팅창](dot-chat/images/tabs.png)

- **한글이 입력창에 바로 보입니다.** 조합 중인 글자가 밑줄과 함께 커서 자리에 나타납니다. 윈도우에서는 쓰던 한글 입력기를 그대로 씁니다.
  채팅창을 닫으면 입력기를 잠시 떼어 놓아서, 한글 상태에서도 걷기와 단축키가 그대로 됩니다.

  ![조합 중인 한글](dot-chat/images/hangul.png)
- **누가 말했는지 얼굴로 보입니다.** 공지와 시스템 메시지에는 확성기 그림이 붙습니다.
- **부드럽게 움직입니다.** 새 메시지는 아래에서 밀려 올라오고, 입력창은 열 때 스르륵 올라옵니다.
- **탭으로 나눠 봅니다.** `전체` · `귓속말` · `공지·메시지`. 안 본 메시지는 숫자로 알려 줍니다. 채팅을 닫으면 모든 메시지가 보입니다.
- **채팅창을 마우스로 옮깁니다.** 채팅을 열고(`T`) 메시지나 아래의 ✥ 단추를 끌면 됩니다. 자리는 기억되고, 게임 창 크기를 바꿔도 화면 밖으로 나가지 않습니다. ⟳ 단추를 누르면 처음 자리로 돌아갑니다.

![채팅창 옮기기](dot-chat/images/move.png)

### 파일을 넣는 곳
파일은 [릴리스](https://github.com/Doteuu-Graphics/Dot_Plugins/releases)에서 받습니다.

| 파일 | 넣는 곳 |
| --- | --- |
| `dot-chat-fabric-….jar` | Fabric을 쓰는 **플레이어**와 Fabric **서버**의 `mods` 폴더. [Fabric API](https://modrinth.com/mod/fabric-api)도 필요합니다 |
| `dot-chat-neoforge-….jar` | NeoForge를 쓰는 **플레이어**와 NeoForge **서버**의 `mods` 폴더 |
| `dot-chat-paper-….jar` | Paper **서버**의 `plugins` 폴더 |
| `dot-chat-velocity-….jar` | Velocity **프록시**의 `plugins` 폴더 |

내 서버에 맞는 줄만 보면 됩니다.

| 서버 종류 | 플레이어 | 서버 |
| --- | --- | --- |
| 모드 서버 (Fabric) | fabric | fabric |
| 모드 서버 (NeoForge) | neoforge | neoforge |
| 플러그인 서버 (Paper 하나) | fabric 또는 neoforge | paper |
| 네트워크 (Velocity + 서버 여럿) | fabric 또는 neoforge | 프록시에 velocity, 뒤쪽 서버에는 필요하면 paper |
| 내가 관리하지 않는 서버 | fabric 또는 neoforge | 넣지 않아도 됩니다 |

- **서버에는 꼭 넣지 않아도 됩니다.** 플레이어 모드만 있으면 메시지 모양을 보고 나눕니다. 채팅 플러그인이 모양을 많이 바꾼 서버에서는 틀릴 수 있는데, 서버에도 넣으면 더 정확해집니다.
- **모드가 없는 플레이어도 그대로 접속할 수 있습니다.** 평소와 같은 채팅이 보입니다.
- 서버 쪽은 "이 메시지는 귓속말입니다" 같은 짧은 표시만 보냅니다. 대화 내용은 보내거나 저장하지 않습니다. 자세한 것은 [주고받는 형식](docs/guides/dot-chat-protocol.md)에 있습니다.

### 설정
채팅을 열고 탭 옆의 톱니 단추를 누르면 됩니다. 얼굴, 움직임, 탭, 한글 입력을 따로 끌 수 있습니다.

- **전체 탭에 대화만**: `전체` 탭은 처음에 모든 메시지를 보여 줍니다. 이것을 켜면 귓속말과 공지를 빼고 모두에게 한 말만 보입니다.
- **한글 입력**
  - `자동`: 윈도우에서는 윈도우 입력기를, 다른 곳에서는 내장 두벌식을 씁니다.
  - `내장 두벌식`: 입력기 없이 모드가 직접 한글을 만듭니다. 한/영 키나 오른쪽 `Alt`로 바꿉니다. 채팅, 모루, 검색창 같은 한 줄 입력칸에서만 됩니다(표지판과 책에서는 안 됩니다).

### 다른 모드와 함께 쓰기
caramelChat, Chat Heads, Chat Animation과 하는 일이 겹칩니다. 이미 들어 있으면 도트 챗은 **겹치는 기능만 스스로 끄고** 그 모드에 맡깁니다. 쓰던 모드팩에 그냥 넣어도 되고, 도트 챗만 쓰고 싶으면 세 모드를 빼면 됩니다.

### 아직 안 되는 것
- 입력창은 화면 맨 아래에 있습니다. 옮겨지는 것은 메시지 창입니다.
- 1.21.1만 지원합니다.

---

## 도트 점검

![점검을 세는 화면](dot-maintenance/images/countdown.png)

- **점검이 다가오면 모두의 화면 가운데에 알립니다.** 1시간 · 30분 · 10분 · 5분 · 3분 · 1분 · 30초 전, 그리고 10초부터는 숫자를 셉니다. 5분 전부터는 안전한 곳에 머물러 달라고 함께 알립니다.
- **정기 점검인지 긴급 점검인지**, 이유와 끝나는 시각도 보여 줍니다.
- **점검하는 동안에는 운영자와 정해 둔 사람만 들어올 수 있습니다.** 다른 사람에게는 이유와 끝나는 시각이 보이고, 서버 목록에도 점검 중이라고 나옵니다.
- **서버에만 넣으면 됩니다.** 플레이어는 아무것도 깔지 않아도 됩니다. [Fabric API](https://modrinth.com/mod/fabric-api)가 필요합니다.

| 명령 | 하는 일 |
| --- | --- |
| `/점검` | 지금 점검 중인지, 다음 점검이 언제인지 (누구나) |
| `/점검 시작 [이유]` | 긴급 점검을 바로 시작 |
| `/점검 예약 <분> [이유]` | 몇 분 뒤에 긴급 점검을 시작 |
| `/점검 끝내기` | 점검을 끝내거나 예약을 취소 |

영어로는 `/maintenance` `start` · `in` · `end`입니다. 시작과 끝내기는 권한 3단계 이상의 운영자만 쓸 수 있습니다.

매일 하는 정기 점검은 도트 서버 엔진이 서버 폴더의 `dot/maintenance.json`에 적어 줍니다. 손으로 써도 됩니다.
```json
{
  "schemaVersion": 1,
  "windows": [{ "id": "jan-2", "kind": "scheduled", "startsAt": "2027-01-02T05:00:00Z", "endsAt": "2027-01-02T05:30:00Z", "message": "정기 점검입니다." }],
  "allow": { "ops": true, "names": ["Builder"] }
}
```
시각은 세계 표준시(UTC)입니다. 한국 시각에서 9시간을 빼면 됩니다.

---

## 도트 메일

![메일에 든 아이템](dot-mail/images/letter.png)

- **접속해 있지 않아도 받습니다.** 접속해 있으면 바로 알림이 뜨고, 아니면 다음에 들어왔을 때 알려 줍니다. 모두에게 보낸 메일은 나중에 처음 들어온 사람도 받습니다.
- **아이템을 원하는 만큼 넣습니다.** 설치된 모드의 아이템도 됩니다. 한 통에 27가지, 한 가지에 6400개까지입니다.
- **아이템이 사라지거나 두 번 나오지 않습니다.** 가방이 꽉 차면 들어가는 만큼만 주고 나머지는 메일에 남겨 둡니다. 받은 기록은 가방과 같은 파일에 함께 저장돼서, 서버가 갑자기 꺼지거나 백업으로 되돌려도 어긋나지 않습니다.
- **서버에만 넣으면 됩니다.** 메일함은 상자 화면으로 열립니다. [Fabric API](https://modrinth.com/mod/fabric-api)가 필요합니다.

| 명령 | 하는 일 |
| --- | --- |
| `/메일` | 메일함 열기 |
| `/메일 받기` | 모든 메일의 아이템 받기 |
| `/메일 보내기 모두 "제목" "내용" [아이템] [개수]` | 모두에게 보내기 (권한 3단계 이상 운영자) |
| `/메일 보내기 <이름> "제목" "내용" [아이템] [개수]` | 한 사람에게 보내기 (권한 3단계 이상 운영자) |

영어로는 `/mail` `take` · `send` · `all`입니다. 아이템을 여러 가지 넣거나 기간을 정하는 일은 도트 서버 엔진에서 합니다.

- 서버를 켜면 보낼 수 있는 모든 아이템의 이름을 `dot/items.json`에 적습니다. 마인크래프트 아이템의 한글 이름은 처음 한 번 Mojang 서버에서 받아 옵니다. 인터넷이 안 되면 영어로 적힙니다.
- 다른 모드는 [`MailApi`](dot-mail/fabric/src/main/java/com/doteuu/mail/api/MailApi.java)로 메일함을 읽고 아이템을 받게 할 수 있습니다.

두 모드가 쓰는 파일의 형식은 [Doteuu_Core](https://github.com/Doteuu-Graphics/Doteuu_Core)의 `docs/specs`에서 정합니다.

---

## 직접 만들기 (개발자)

JDK 21 이상이 필요합니다(다른 버전이 더 필요하면 Gradle이 받습니다). 명령 하나로 모든 파일을 만들고 시험합니다. 결과는 `build/release`에 모입니다.

```
./gradlew build
```

| 명령 | 하는 일 |
| --- | --- |
| `./gradlew :dot-chat:fabric:runChatTest` | 게임을 켜고 채팅을 직접 써 보는 시험. 결과와 화면은 `dot-chat/fabric/run/test/chat-test` |
| `./gradlew :dot-chat:neoforge:runChatTest` | 같은 시험을 NeoForge에서. `-Pjar`를 붙이면 배포할 jar로 합니다 |
| `./gradlew :dot-chat:fabric:runReleaseTest` | 배포할 jar로 하는 같은 시험. `-Pothers`를 붙이면 겹치는 세 모드도 함께 넣습니다 |
| `./gradlew :dot-chat:fabric:runChatTest -Prole=keyboard` | 윈도우 한글 입력기로 실제 키를 누르는 시험. 도는 동안 키보드와 마우스를 만지지 마십시오 |
| `:dot-chat:velocity:runVelocity`, `-Prole=host`, `-Prole=guest` | 셋을 함께 켜면 Velocity를 거쳐 두 사람이 접속하는 시험. 이 컴퓨터 안에서만 연결됩니다 |
| `./gradlew :dot-maintenance:fabric:runServerTest -Prole=host`, `-Prole=guest` | 둘을 함께 켜면 두 사람으로 점검을 처음부터 끝까지 겪어 보는 시험. 이 컴퓨터 안에서만 연결됩니다 |
| `./gradlew :dot-mail:fabric:runMailTest -Prole=host`, `-Prole=guest` | 같은 방법으로 메일을 보내고 받는 시험. 두 시험 모두 이름을 `runReleaseTest`로 바꾸면 배포할 jar로 합니다 |
| `./gradlew :dot-translate:fabric:runTranslateTest` | 게임을 켜고 이름표·표지판·책·아이템 이름이 번역되어 보이는지 보는 시험. 결과와 화면은 `dot-translate/fabric/run/host/test` |
| `./gradlew :dot-translate:fabric:runPack -Ppack=<게임 폴더>` | 배포할 jar를 모드팩 전체와 함께 켜고, 모든 구조물의 이름·표지판·책에서 번역이 없는 글을 찾아 그 폴더의 `test/left.txt`에 적습니다. 팩의 게임 폴더를 복사해서 쓰십시오 |

새 버전을 배포할 때는 `./gradlew build` 뒤에 `python -I tools/make_index.py <모드>`로 `index.json`에 버전을 넣고,
`build/release`에서 그 모드의 **바로 그 파일들**을 `<모드>-v<버전>` 태그의 릴리스에 올립니다.

## 라이선스
[LGPL-3.0-only](LICENSE)입니다. 모드팩과 서버에 자유롭게 넣을 수 있고, 고쳐서 나눠 줄 때는 고친 소스도 같은 조건으로 공개해야 합니다.
도트 챗은 caramelChat, Chat Heads, Chat Animation에서 아이디어를 얻었지만 코드와 그림은 모두 새로 만들었습니다([NOTICE](NOTICE)).

마인크래프트 공식 제품이 아니며, Mojang이나 Microsoft와 관련이 없습니다.

---

## 도트 번역

모드의 글은 언어 파일로 번역할 수 있지만, 데이터 팩의 트레이너 이름이나 구조물 안의 표지판과 책처럼 **영어로 그대로 적힌 글**은 그럴 수 없습니다.
도트 번역은 그런 글을 게임이 화면에 보여 줄 때 번역으로 바꿔 줍니다.

- **플레이어만 넣으면 됩니다.** 서버와 데이터 팩은 고치지 않습니다. 저장된 글도 그대로라서, 이미 만들어진 지형의 책과 표지판에도 바로 적용되고 모드를 빼면 원래대로 보입니다.
- **번역은 언어 파일에 적습니다.** 리소스 팩이나 모드의 `assets/<아무 이름>/lang/ko_kr.json`에 아래 키로 넣습니다. 다른 언어도 그 언어 파일에 같은 방법으로 넣으면 됩니다.
- 모드에는 번역이 들어 있지 않습니다.

| 키 | 바꾸는 것 |
| --- | --- |
| `dot_translate.text.<적힌 글>` | 글 조각이 이것과 똑같으면 어디서나 (이름표, 채팅, 아이템 이름, 대화) |
| `dot_translate.key.<번역 키>` | 다른 모드나 팩에 이미 있는 번역. 불러오는 순서와 상관없이 이것을 씁니다 |
| `dot_translate.sign.<적힌 글>` | 표지판의 한 줄 |
| `dot_translate.page.<적힌 글>` | 책의 한 쪽 전체. 색과 굵기는 빼고 글자만 적습니다. 번역에는 `§` 색 코드나 [JSON 텍스트](https://minecraft.wiki/w/Text_component_format)를 쓸 수 있습니다 |
| `dot_translate.page.#<지문>` | 같은 기능인데, 원문을 팩에 싣고 싶지 않을 때. 지문은 그 쪽 글자(UTF-8)의 SHA-256 앞 16자리입니다 |

```json
{
  "dot_translate.text.Guide": "안내인",
  "dot_translate.key.item.minecraft.stick": "나뭇가지",
  "dot_translate.sign.Keep out!": "들어오지 마십시오!",
  "dot_translate.page.Chapter 1\nThe road north is closed.": "§l1장§r\n북쪽 길은 막혔습니다."
}
```
