package com.ppl.erp.common;

public class R<T> {

    public static final int SUCCESS = 0;
    public static final int FAIL = 1;

    private int code;
    private String message;
    private T data;

    public static <T> R<T> ok() {
        return ok(null);
    }

    public static <T> R<T> ok(T data) {
        R<T> r = new R<>();
        r.code = SUCCESS;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> R<T> fail(String message) {
        return fail(FAIL, message);
    }

    public static <T> R<T> fail(int code, String message) {
        return fail(code, message, null);
    }

    public static <T> R<T> fail(int code, String message, T data) {
        R<T> r = new R<>();
        r.code = code;
        r.message = message;
        r.data = data;
        return r;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
