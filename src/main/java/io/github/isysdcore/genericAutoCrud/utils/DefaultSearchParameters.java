/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package io.github.isysdcore.genericAutoCrud.utils;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 *
 * @author domingos.fernando
 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class DefaultSearchParameters {

    private int page = Constants.PAGE_INDEX;
    private int size = Constants.PAGE_SIZE;
    private int sort = Constants.PAGE_SORT;
    private String query = "id==*";

    /**
     *
     * @param actualPage
     * @param actualSize
     * @param actualSort
     * @return
     */
    private static final int MAX_PAGE_SIZE = 1000;

    public static Pageable preparePages(int actualPage, int actualSize, int actualSort) {
        int page = Math.max(actualPage, 0);
        int size = Math.min(Math.max(actualSize, 1), MAX_PAGE_SIZE);

        return actualSort > 0 ? PageRequest.of(page, size, Sort.by("createdAt").ascending())
                : PageRequest.of(page, size, Sort.by("createdAt").descending());
    }

}
