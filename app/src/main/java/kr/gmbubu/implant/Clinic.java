package kr.gmbubu.implant;

/**
 * 치과 정보. 앱을 만들기 전에 이 파일의 값만 바꾸면 됩니다.
 */
public final class Clinic {
    private Clinic() {}

    /** 치과 이름 */
    public static final String NAME = "광명부부치과";

    /** 홈페이지 주소 (https:// 로 시작) */
    public static final String HOMEPAGE_URL = "https://cheongdo-bubu-dental.netlify.app";

    /** 대표 전화번호: 숫자와 - 만 (예: 02-123-4567) */
    public static final String PHONE = "054-371-0275";

    /** 앱 안에서 열어도 되는 주소(이 문자열이 들어간 주소만 앱 안에서 열고, 나머지는 브라우저로 엽니다) */
    public static final String HOMEPAGE_HOST = "cheongdo-bubu-dental.netlify.app";
}
