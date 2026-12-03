package com.stacktion.textbook.book.repository;

import com.stacktion.textbook.book.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, Long> {

}
