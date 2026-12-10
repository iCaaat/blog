package com.quzhijie.server.features.blog.service;

import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.service.StoredFileService;
import lombok.RequiredArgsConstructor;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Image;
import org.commonmark.parser.Parser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ArticleImageService {
    private static final Parser MARKDOWN = Parser.builder().build();
    private static final Pattern REFERENCE = Pattern.compile(
            "article-image:([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})");

    private final PostService posts;
    private final StoredFileService files;

    public void requireAvailable(String markdown) {
        for (String id : imageIds(markdown)) {
            try {
                if (isArticleImage(files.find(id, false))) continue;
            } catch (ResponseStatusException missing) {
                if (missing.getStatusCode() != HttpStatus.NOT_FOUND) throw missing;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "正文引用的图片不存在或不可用于文章，请移除引用或重新上传");
        }
    }

    public StoredFileService.FileContent publishedImage(String slug, String fileId) {
        var post = posts.findPublishedBySlug(slug);
        if (post == null || !imageIds(post.getBodyMarkdown()).contains(fileId)) throw notFound();
        return files.content(fileId, false, true, FilePurpose.ARTICLE_IMAGE);
    }

    private static boolean isArticleImage(StoredFile file) {
        return FilePurpose.ARTICLE_IMAGE.name().equals(file.getPurpose()) && file.getContentType().startsWith("image/");
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "文章图片不存在");
    }

    private static Set<String> imageIds(String markdown) {
        Set<String> ids = new LinkedHashSet<>();
        MARKDOWN.parse(markdown).accept(new AbstractVisitor() {
            @Override
            public void visit(Image image) {
                var reference = REFERENCE.matcher(image.getDestination());
                if (reference.matches()) ids.add(reference.group(1));
            }
        });
        return ids;
    }
}
