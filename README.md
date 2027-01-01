# 도트 플러그인 (Dot Plugins)

도트 그래픽스의 공식 마인크래프트 모드와 플러그인을 모아 두는 곳이에요. 직접 내려받아 써도 되고,
[도트 퍼블리셔](https://github.com/Doteuu-Graphics/Doteuu_Publisher) 같은 도트 프로그램은 [`index.json`](index.json)을 읽어 알맞은 파일을 찾아요.

| 이름 | 하는 일 | 게임 버전 | 상태 |
| --- | --- | --- | --- |
| [도트 챗 (Dot Chat)](#도트-챗) | 한글 입력, 플레이어 얼굴, 부드러운 움직임, 탭, 옮길 수 있는 채팅창 | 1.21.1 | [0.1.0 내려받기](https://github.com/Doteuu-Graphics/Dot_Plugins/releases/tag/dot-chat-v0.1.0) |

---

## 도트 챗

![탭이 있는 채팅창](dot-chat/images/tabs.png)

- **한글이 입력창에 바로 보여요.** 조합 중인 글자가 밑줄과 함께 커서 자리에 나타나요. 윈도우에서는 쓰던 한글 입력기를 그대로 써요.
  채팅창을 닫으면 입력기를 잠시 떼어 놓아서, 한글 상태에서도 걷기와 단축키가 그대로 돼요.

  ![조합 중인 한글](dot-chat/images/hangul.png)
- **누가 말했는지 얼굴로 보여요.** 공지와 시스템 메시지에는 확성기 그림이 붙어요.
- **부드럽게 움직여요.** 새 메시지는 아래에서 밀려 올라오고, 입력창은 열 때 스르륵 올라와요.
- **탭으로 나눠 봐요.** `전체` · `귓속말` · `공지·메시지`. 안 본 메시지는 숫자로 알려 줘요. 채팅을 닫으면 모든 메시지가 보여요.
- **채팅창을 마우스로 옮겨요.** 채팅을 열고(`T`) 메시지나 아래의 ✥ 단추를 끌면 돼요. 자리는 기억되고, 게임 창 크기를 바꿔도 화면 밖으로 나가지 않아요. ⟳ 단추를 누르면 처음 자리로 돌아가요.

![채팅창 옮기기](dot-chat/images/move.png)

### 어떤 파일을 어디에 넣나요?
파일은 [릴리스](https://github.com/Doteuu-Graphics/Dot_Plugins/releases)에서 받아요.

| 파일 | 넣는 곳 |
| --- | --- |
| `dot-chat-fabric-….jar` | Fabric을 쓰는 **플레이어**와 Fabric **서버**의 `mods` 폴더. [Fabric API](https://modrinth.com/mod/fabric-api)도 필요해요 |
| `dot-chat-neoforge-….jar` | NeoForge를 쓰는 **플레이어**와 NeoForge **서버**의 `mods` 폴더 |
| `dot-chat-paper-….jar` | Paper **서버**의 `plugins` 폴더 |
| `dot-chat-velocity-….jar` | Velocity **프록시**의 `plugins` 폴더 |

내 서버에 맞는 줄만 보면 돼요.

| 서버 종류 | 플레이어 | 서버 |
| --- | --- | --- |
| 모드 서버 (Fabric) | fabric | fabric |
| 모드 서버 (NeoForge) | neoforge | neoforge |
| 플러그인 서버 (Paper 하나) | fabric 또는 neoforge | paper |
| 네트워크 (Velocity + 서버 여럿) | fabric 또는 neoforge | 프록시에 velocity, 뒤쪽 서버에는 필요하면 paper |
| 내가 관리하지 않는 서버 | fabric 또는 neoforge | 넣지 않아도 돼요 |

- **서버에는 꼭 넣지 않아도 돼요.** 플레이어 모드만 있으면 메시지 모양을 보고 나눠요. 채팅 플러그인이 모양을 많이 바꾼 서버에서는 틀릴 수 있는데, 서버에도 넣으면 더 정확해져요.
- **모드가 없는 플레이어도 그대로 접속할 수 있어요.** 평소와 같은 채팅이 보여요.
- 서버 쪽은 "이 메시지는 귓속말이에요" 같은 짧은 표시만 보내요. 대화 내용은 보내거나 저장하지 않아요. 자세한 것은 [주고받는 형식](docs/guides/dot-chat-protocol.md)에 있어요.

### 설정
채팅을 열고 탭 옆의 톱니 단추를 누르면 돼요. 얼굴, 움직임, 탭, 한글 입력을 따로 끌 수 있어요.

- **전체 탭에 대화만**: `전체` 탭은 처음에 모든 메시지를 보여 줘요. 이것을 켜면 귓속말과 공지를 빼고 모두에게 한 말만 보여요.
- **한글 입력**
  - `자동`: 윈도우에서는 윈도우 입력기를, 다른 곳에서는 내장 두벌식을 써요.
  - `내장 두벌식`: 입력기 없이 모드가 직접 한글을 만들어요. 한/영 키나 오른쪽 `Alt`로 바꿔요. 채팅, 모루, 검색창 같은 한 줄 입력칸에서만 돼요(표지판과 책에서는 안 돼요).

### 다른 모드와 함께 쓰기
caramelChat, Chat Heads, Chat Animation과 하는 일이 겹쳐요. 이미 들어 있으면 도트 챗은 **겹치는 기능만 스스로 끄고** 그 모드에 맡겨요. 쓰던 모드팩에 그냥 넣어도 되고, 도트 챗만 쓰고 싶으면 세 모드를 빼면 돼요.

### 아직 안 되는 것
- 입력창은 화면 맨 아래에 있어요. 옮겨지는 것은 메시지 창이에요.
- 1.21.1만 지원해요.

---

## 직접 만들기 (개발자)

JDK 21 이상이 필요해요(다른 버전이 더 필요하면 Gradle이 받아요). 명령 하나로 네 파일을 만들고 시험해요. 결과는 `build/release`에 모여요.

```
./gradlew build
```

| 명령 | 하는 일 |
| --- | --- |
| `./gradlew :dot-chat:fabric:runChatTest` | 게임을 켜고 채팅을 직접 써 보는 시험. 결과와 화면은 `dot-chat/fabric/run/test/chat-test` |
| `./gradlew :dot-chat:neoforge:runChatTest` | 같은 시험을 NeoForge에서. `-Pjar`를 붙이면 배포할 jar로 해요 |
| `./gradlew :dot-chat:fabric:runReleaseTest` | 배포할 jar로 하는 같은 시험. `-Pothers`를 붙이면 겹치는 세 모드도 함께 넣어요 |
| `./gradlew :dot-chat:fabric:runChatTest -Prole=keyboard` | 윈도우 한글 입력기로 실제 키를 누르는 시험. 도는 동안 키보드와 마우스를 만지지 마세요 |
| `:dot-chat:velocity:runVelocity`, `-Prole=host`, `-Prole=guest` | 셋을 함께 켜면 Velocity를 거쳐 두 사람이 접속하는 시험. 이 컴퓨터 안에서만 연결돼요 |

새 버전을 배포할 때는 `./gradlew build` 뒤에 `python -I tools/make_index.py dot-chat`으로 `index.json`에 버전을 넣고,
`build/release`의 **바로 그 파일들**을 `dot-chat-v<버전>` 태그의 릴리스에 올려요.

## 라이선스
[LGPL-3.0-only](LICENSE)예요. 모드팩과 서버에 자유롭게 넣을 수 있고, 고쳐서 나눠 줄 때는 고친 소스도 같은 조건으로 공개해야 해요.
도트 챗은 caramelChat, Chat Heads, Chat Animation에서 아이디어를 얻었지만 코드와 그림은 모두 새로 만들었어요([NOTICE](NOTICE)).

마인크래프트 공식 제품이 아니며, Mojang이나 Microsoft와 관련이 없어요.
