<p align="center">
  <img src="docs/images/feature_graphic.png" alt="나도작가 - 소설 창작 준비단계" width="720">
</p>

<h1 align="center">나도작가</h1>

<p align="center">
  질문에 답하며 소설의 인물, 사건, 배경을 설계하는 <b>중학교 국어 수업용 창작 준비 앱</b>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.nadojakga.app">
    <img src="https://img.shields.io/badge/Google_Play-다운로드-414141?logo=googleplay&logoColor=white" alt="Google Play">
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Firebase-Auth_|_Firestore-FFCA28?logo=firebase&logoColor=black" alt="Firebase">
</p>

---

## 소개

학생들은 소설을 쓰라고 하면 첫 문장부터 막히곤 합니다. **나도작가**는 쓰기 전 단계에서
**7단계 18개 질문**을 하나씩 던져, 답을 채우다 보면 이야기의 설계도가 완성되도록 돕습니다.

학생은 같은 반 친구들과 작품을 돌려 읽고, 교사는 우리 학교 학생들의 작품을 학급별로 모아 봅니다.
현재 Google Play 스토어에 출시되어 있습니다.

### 개발 배경

중학교 국어 교사인 어머니의 소설 창작 수업을 돕기 위해 만들었습니다.
문서로 정리되어 있던 창작 질문을 휴대폰 앱으로 옮기고, 학생들이 쓴 답을 한곳에 모아 서로 읽을 수 있게 하는 것이 출발점이었습니다.

- **개발 인원**: 1인 (기획, 디자인, 개발, 스토어 출시)
- **개발 기간**: 약 1개월
- **개발 방식**: AI 코딩 도구를 적극 활용한 바이브 코딩

## 스크린샷

<p align="center">
  <img src="docs/images/store_1.png" width="200" alt="질문에 답하며 인물을 설계해요">
  <img src="docs/images/store_2.png" width="200" alt="사건 전개 방법을 골라 보세요">
  <img src="docs/images/store_5.png" width="200" alt="구상한 내용을 PDF로 정리해요">
  <img src="docs/images/store_8.png" width="200" alt="선생님은 학급별로 모아 봐요">
</p>

## 주요 기능

### ✍️ 질문을 따라가는 창작 설계
- **7단계 18개 질문**: 주제와 장르 → 시점과 배경 → 등장인물 → 주인공 깊이 보기 → 사건 설계 → 사건 구체화 → 마지막 장면
- 주인공의 욕망, 두려움, 약점, 과거까지 차근차근 정리
- 수수께끼와 추리, 반전, 위기 극복 등 사건 전개 방법을 골라 보는 선택형 문항
- 답하지 않은 질문은 건너뛰었다가 나중에 채우기, 작품 여러 개 만들기

### 💾 자동 저장과 PDF 내보내기
- 입력하는 즉시 자동 저장, 인터넷이 끊겨도 기기에 보관했다가 다시 연결되면 동기화
- 답한 내용을 PDF 문서로 정리해 기기에 저장하고 카카오톡, Gmail 등으로 바로 공유

### 🏫 학급 단위 공유
| 사용자 | 가입 방법 | 볼 수 있는 작품 |
|---|---|---|
| **학생** | 아이디, 학교, 학년, 반, 조, 이름 | 내 작품 + 같은 학교 같은 반의 공개 작품 |
| **교사** | 시도교육청 업무 메일 인증 | 우리 학교 전체의 공개 작품 (학년, 반별 필터) |
| **일반** | 아이디, 비밀번호 | 내 작품만 |

- 공개, 비공개는 학생이 직접 정하며 **비공개 작품은 교사도 볼 수 없음**
- 부적절한 작품은 학생이 신고하고, 교사가 확인 후 해제 또는 삭제
- 교사는 예시 작품을 써서 원하는 반에만 공유 가능

## 설계하며 고민한 점

- **학교 소속 확인**: 학교 이름을 직접 입력받지 않고, 교육부 나이스(NEIS) 교육정보 개방 API로
  실제 존재하는 학교만 검색해서 고르게 했습니다. 같은 이름의 학교를 구분하도록 주소를 함께 보여 줍니다.
- **학생 개인정보 최소화**: 중학생에게 이메일을 요구하지 않도록, 아이디를 내부적으로만 인증용 주소로
  바꾸어 Firebase Authentication을 사용했습니다. 위치, 연락처, 사진은 수집하지 않고, 광고와 결제가 없으며,
  탈퇴하면 계정과 작품이 모두 삭제됩니다.
- **공개 범위는 학생이 결정**: 비공개 작품은 교사에게도 보이지 않도록 해, 학생이 부담 없이 구상할 수 있게 했습니다.
- **수업 현장의 조건**: 한 교실이 학교 와이파이로 동시에 가입하는 상황, 오프라인 상태, 구형 안드로이드 기기를 고려했습니다.

## 가장 어려웠던 문제: 교사인지 어떻게 확인할까

교사 계정은 같은 학교 학생 전체의 공개 작품을 보고 삭제할 수 있는 권한을 가집니다.
그래서 "이 사람이 정말 그 학교 선생님인가"를 확인하는 것이 앱 전체에서 가장 중요한 문제였습니다.

**처음 방식: 교사 인증 코드**

관리자가 교사에게 인증 코드를 따로 나눠 주고, 가입할 때 코드를 입력하게 했습니다.
하지만 코드는 한 번 퍼지면 누구나 교사로 가입할 수 있고, 학교가 늘어날 때마다 코드를 만들고 전달하는 일이 관리자에게 남았습니다.

**바꾼 방식: 시도교육청 업무 메일 인증**

교사라면 누구나 교육청 업무 메일을 가지고 있다는 점에 착안했습니다.

1. 17개 시도교육청 메일 도메인(`sen.go.kr`, `goe.go.kr` 등)으로만 교사 가입을 허용하고, 그 메일로 보낸 인증 링크를 눌러야 가입이 끝나게 했습니다.
2. 메일 도메인의 교육청 지역에 있는 학교만 고를 수 있게 해, 다른 지역 학교의 교사로 가입할 수 없게 했습니다.
3. 이 검사를 앱 화면에만 두지 않고 **Firestore 보안 규칙**에도 넣었습니다. 서버가 인증 토큰의 메일 인증 여부와 도메인을 직접 확인하므로, 앱을 변조해도 교사 권한을 얻을 수 없습니다.
4. 예전 코드 방식으로 가입한 교사 계정은 로그인할 때 자동으로 감지해, 계정을 정리하고 메일 인증으로 다시 가입하도록 안내하는 화면을 만들었습니다. 쓰지 않게 된 코드 데이터는 보안 규칙에서 접근을 막았습니다.

덕분에 관리자가 코드를 나눠 줄 필요가 없어졌고, 교사 신원 확인을 교육청 메일 시스템에 맡길 수 있게 되었습니다.

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 언어 / UI | Kotlin, Jetpack Compose, Material 3 |
| 구조 | 단일 Activity, ViewModel, Repository, Kotlin Coroutines |
| 백엔드 | Firebase Authentication, Cloud Firestore (서울 리전), Firebase App Check (Play Integrity) |
| 외부 API | 나이스(NEIS) 교육정보 개방포털 학교 기본정보 |
| 대상 플랫폼 | Android 8.0 (API 26) 이상, targetSdk 36 |

## 빌드 방법

> 보안을 위해 Firebase 설정 파일과 서명 키는 저장소에 포함되어 있지 않습니다.
> 직접 빌드하려면 본인의 Firebase 프로젝트가 필요합니다.

1. Firebase 프로젝트를 만들고 패키지 이름으로 Android 앱을 등록한 뒤 `google-services.json`을 `app/`에 넣습니다.
2. Firebase 콘솔에서 **Authentication > 이메일/비밀번호** 로그인을 켭니다.
3. **Firestore Database**를 만들고 `firebase/firestore.rules`의 보안 규칙을 적용합니다.
4. (선택) `local.properties`에 나이스 API 인증키를 넣습니다. 없어도 학교 검색은 동작합니다.
   ```properties
   neis.apiKey=발급받은_인증키
   ```
5. 빌드합니다.
   ```bash
   ./gradlew assembleDebug
   ```

## 문의

버그 제보나 문의는 [GitHub Issues](../../issues)에 남겨 주세요.

## 저작권

Copyright © 2026 rlacksals0618. All rights reserved.

이 저장소의 소스 코드, 질문 문항, 이미지는 포트폴리오 열람 목적으로 공개되어 있습니다.
저작권자의 서면 허락 없이 복제, 수정, 배포, 상업적 이용을 할 수 없습니다. 자세한 내용은 [LICENSE](LICENSE)를 참고하세요.
