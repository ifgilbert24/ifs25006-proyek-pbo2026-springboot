package org.delcom.ifs25006springbootpayroll.domain.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;

import java.util.List;

/**
 * Repositori penyimpanan umpan balik kualitas jawaban AI oleh pengguna.
 */
public interface IAiFeedbackRepository {

    AiFeedback save(AiFeedback feedback);

    List<AiFeedback> findRecent(int limit);

    long countHelpful(boolean helpful);
}
