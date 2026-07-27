package com.iris.framework.extract;

/**
 * 文档形态。
 */
public enum DocumentStructureType {
    /** 以可选中文字为主，无明显有效插图 */
    TEXT,
    /** 扫描件 / 纯图，几乎无可选中文字 */
    SCAN,
    /** 正文 + 嵌入图片 */
    MIXED
}
