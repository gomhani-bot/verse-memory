# 말씀 암송 · 갤럭시 설치 프로젝트

Android WebView에 기존 HTML을 넣습니다. GitHub Actions에서 빌드하므로 컴퓨터에 개발 도구를 설치할 필요가 없습니다.

## 1. GitHub에 로그인하기

[GitHub 로그인](https://github.com/login)을 엽니다. 계정이 없으면 화면의 **Create an account**를 누르고 이메일 인증을 완료합니다. 비밀번호는 GitHub 화면에만 입력합니다.

## 2. 저장소 만들기

[새 저장소 만들기](https://github.com/new)를 엽니다. **Repository name**에 `verse-memory`를 입력하고 **Public**을 선택합니다. **Add a README file**을 켜고 **Create repository**를 누릅니다. 공개 저장소에는 앱 소스와 공개해도 되는 장절 목록만 올립니다. 작성한 개인 구절과 복습 기록은 앱에 저장됩니다.

## 3. 파일 올리기

1. 프로젝트 ZIP을 압축 해제합니다.
2. 원래 사용하던 `verse-memory.html`을 압축을 푼 폴더에서 `settings.gradle`과 같은 위치에 복사합니다. 채팅에 붙인 내용과 같은 버전이어야 합니다.
3. 별도로 올리신 프레임을 사용하려면 같은 위치에 `13620.jpg`를 복사합니다. 이 파일이 없으면 HTML 안에 이미 들어 있는 프레임을 사용합니다.
4. GitHub 저장소의 **Code → Add file → Upload files**를 누릅니다. `app`, `web`, `settings.gradle`, `verses.json`, `verse-memory.html`과 선택한 이미지 파일을 끌어 놓습니다. **Commit changes**를 누릅니다.
5. **Add file → Create new file**을 누릅니다. 파일 이름 칸에 `.github/workflows/build.yml`을 입력합니다. 압축을 푼 프로젝트의 같은 파일 내용을 붙여넣고 **Commit changes**를 누릅니다. 파일별 코드 문서에서도 이 내용을 복사할 수 있습니다.

## 4. APK 내려받기

1. 저장소 상단의 **Actions**를 누릅니다.
2. **갤럭시 APK 빌드**를 선택합니다. 자동 빌드가 보이지 않으면 **Run workflow → Run workflow**를 누릅니다.
3. 최신 실행을 열고 초록 체크 표시가 뜰 때까지 기다립니다.
4. 화면 아래 **Artifacts → verse-memory-apk**를 누릅니다. 다운로드한 ZIP을 풀면 `app-debug.apk`가 나옵니다.

APK는 개인 설치 테스트용입니다. 재빌드 시 GitHub Actions 캐시에 있는 서명 키를 재사용합니다. 캐시가 없어지면 새 서명 키가 생길 수 있습니다. 그 경우 기존 앱을 지우면 앱에 저장한 구절과 복습 기록이 함께 삭제되므로, 삭제 전에 별도로 기록해 두세요. 기존 브라우저에 저장된 기록은 첫 APK 설치 시 자동으로 옮겨지지 않습니다.

## 5. 갤럭시에 설치하기

1. APK를 갤럭시로 옮기거나 갤럭시에서 ZIP을 직접 내려받아 풉니다.
2. **내 파일 → 다운로드**에서 `app-debug.apk`를 누릅니다.
3. 설치가 차단됐다는 창이 뜨면 **설정 → 이 출처 허용**을 켭니다. 이때 표시되는 앱 이름은 APK를 연 앱입니다. 설정을 직접 열 경우 **설정** 상단에서 **출처를 알 수 없는 앱 설치**를 검색할 수 있습니다.
4. 뒤로 돌아와 **설치 → 열기**를 누릅니다.

## 구절 목록 수정하기

저장소에서 **verses.json → 연필 아이콘 → Commit changes**를 누릅니다. `sets`는 추천 모음, `daily`는 오늘의 말씀 순환 목록입니다. 각 구절은 `ref`(장절)와 `topic`(주제)을 가집니다. 앱을 열 때 공개 저장소의 기본 브랜치를 확인합니다. 연결이 끊기면 직전에 받은 목록이나 APK에 담긴 기본 목록을 사용합니다. 기본 네비게이토 60구절은 원본 HTML에 있습니다.

오늘의 말씀은 날짜에 따라 장절을 바꾸고, 같은 장절의 본문을 앱에 입력해 두었다면 함께 표시합니다.

- [네비게이토 주제별 암송](https://www.navigators.org/resource/topical-memory-system/)
- [네비게이토 바퀴 그림](https://www.navigators.org/resource/the-wheel-illustration/)
- [대한성서공회 성경 콘텐츠 저작권 안내](https://bible.bskorea.or.kr/copyright_notice)
- [eBible.org 한국어 1910년 번역 안내](https://ebible.org/kor/copyright.htm)

## 1.1 음성 암송

**본문 입력**과 **암송**에서 **본문 듣기**로 한국어 합성음을 재생하고, **말로 암송하기**로 기기의 음성 인식을 엽니다. 음성 인식은 기기에 설치된 서비스에 따라 인터넷이 필요할 수 있습니다. 앱은 인식 서비스가 넘긴 문장만 받아 채점합니다. 직접 쓰기와 일반 복습은 오프라인에서 동작합니다.

음성 채점은 띄어쓰기와 문장부호를 제외한 글자를 비교합니다. 80점 이상은 통과입니다. 초록색은 일치한 글자, 빨간색은 틀리거나 더해진 글자입니다. 빠진 글자도 별도로 표시합니다.

오늘의 말씀은 날짜별로 기본 목록을 순환합니다. `verses.json`의 `daily` 항목에 `"date": "2026-12-01"` 같은 날짜를 넣으면 해당 날짜에 먼저 표시됩니다. 기본 본문은 eBible.org가 공개 도메인으로 표시한 1910년 한국어 성경입니다. 이미 앱에 입력한 같은 장절의 문장이 있으면 그 문장을 먼저 표시합니다.

- [eBible.org 번역본 이용 안내](https://ebible.org/kor/copyright.htm)
- [공식 USFM 데이터](https://ebible.org/Scriptures/kor_usfm.zip)

## 다른 사람에게 APK 공유하기

지금 설정은 갤럭시에 직접 설치하는 배포용 APK를 만드는 방식입니다. 배포용 키는 처음에 한 번 만들고 이후 빌드에서 같은 키를 사용합니다.

1. 개인으로 보관할 PKCS#12 키를 만듭니다. Java의 `keytool`을 사용하는 경우 아래 명령을 실행하고 새 비밀번호를 입력합니다. 비밀번호와 파일은 별도로 안전하게 보관합니다.

   ```sh
   keytool -genkeypair -storetype PKCS12 -keystore verse-release.p12 -alias verse-memory -keyalg RSA -keysize 2048 -validity 10000
   ```

2. GitHub의 **Settings → Secrets and variables → Actions → New repository secret**에서 키 파일을 base64로 변환한 문자열을 `VERSE_RELEASE_KEY_BASE64`, 키 비밀번호를 `VERSE_RELEASE_PASSWORD`에 등록합니다. 키 파일과 비밀번호는 저장소 파일로 올리지 않습니다.
3. **Actions → 갤럭시 APK 빌드 → Run workflow**에서 **배포용 APK 만들기**를 선택해 실행합니다.
4. 성공한 실행의 **Artifacts → verse-memory-release**를 다운로드합니다. ZIP 안의 `verse-memory-release.apk`가 설치 파일입니다.

배포용 APK의 서명은 기존 테스트 APK와 다릅니다. 이미 테스트 버전을 설치했다면 첫 배포용 설치 전에 테스트 앱에서 필요한 내용을 별도로 보관하세요. 모든 후속 배포 버전은 처음 등록한 키로 서명합니다.
