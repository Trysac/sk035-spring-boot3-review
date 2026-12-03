package demo;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class AuthorService {

    private final AuthorRepository authors;

    public AuthorService(AuthorRepository authors) {
        this.authors = authors;
    }

    public void print(List<Author> list) {
        for (Author a : list) {
            System.out.println(a.getBooks().size());
        }
    }
}
