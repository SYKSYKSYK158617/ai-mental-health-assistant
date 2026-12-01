package com.at.study.aimentalhealthassistant.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PageResult<T> implements Serializable {
    private List<T> records; //当前页数据集合

    private long total; //总记录数

    private int size; //每页记录数

    private int current; //当前页码

    private int pages; //总页数

}