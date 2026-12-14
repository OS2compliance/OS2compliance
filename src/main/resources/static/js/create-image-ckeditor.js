import {
    ClassicEditor,
    AccessibilityHelp,
    Autoformat,
    AutoImage,
    AutoLink,
    Autosave,
    BlockQuote,
    Bold,
    Essentials,
    Heading,
    ImageBlock,
    ImageInline,
    ImageInsertViaUrl,
    ImageResize,
    ImageStyle,
    ImageToolbar,
    ImageUpload,
    Indent,
    IndentBlock,
    Italic,
    Link,
    List,
    Paragraph,
    PasteFromOffice,
    SimpleUploadAdapter,
    Table,
    TableCaption,
    TableCellProperties,
    TableColumnResize,
    TableProperties,
    TableToolbar,
    TextTransformation,
    Underline,
    Undo
} from 'ckeditor5';

var token = document.getElementsByName("_csrf")[0].getAttribute("content");

const editorConfig = {
    toolbar: {
        items: [
            'undo',
            'redo',
            '|',
            'heading',
            '|',
            'bold',
            'italic',
            'underline',
            '|',
            'link',
            'insertTable',
            'blockQuote',
            '|',
            'bulletedList',
            'numberedList',
            'outdent',
            'indent',
            '|',
            'insertImage'
        ],
        shouldNotGroupWhenFull: false
    },
    plugins: [
        AccessibilityHelp,
        Autoformat,
		AutoImage,
		AutoLink,
		Autosave,
		BlockQuote,
		Bold,
		Essentials,
		Heading,
		ImageBlock,
		ImageInline,
		ImageInsertViaUrl,
		ImageResize,
		ImageStyle,
		ImageToolbar,
		ImageUpload,
		Indent,
		IndentBlock,
		Italic,
		Link,
		List,
		Paragraph,
		PasteFromOffice,
		SimpleUploadAdapter,
		Table,
		TableCaption,
		TableCellProperties,
		TableColumnResize,
		TableProperties,
		TableToolbar,
		TextTransformation,
		Underline
    ],
    heading: {
        options: [
            {
                model: 'paragraph',
                title: 'Paragraph',
                class: 'ck-heading_paragraph'
            },
            {
                model: 'heading1',
                view: 'h1',
                title: 'Heading 1',
                class: 'ck-heading_heading1'
            },
            {
                model: 'heading2',
                view: 'h2',
                title: 'Heading 2',
                class: 'ck-heading_heading2'
            },
            {
                model: 'heading3',
                view: 'h3',
                title: 'Heading 3',
                class: 'ck-heading_heading3'
            },
            {
                model: 'heading4',
                view: 'h4',
                title: 'Heading 4',
                class: 'ck-heading_heading4'
            },
            {
                model: 'heading5',
                view: 'h5',
                title: 'Heading 5',
                class: 'ck-heading_heading5'
            },
            {
                model: 'heading6',
                view: 'h6',
                title: 'Heading 6',
                class: 'ck-heading_heading6'
            }
        ]
    },
    image: {
        toolbar: ['imageTextAlternative', '|', 'imageStyle:inline', 'imageStyle:wrapText', 'imageStyle:breakText', '|', 'resizeImage'],
        integrations: [ 'upload', 'url' ]
    },
    simpleUpload: {
        // The URL that the images are uploaded to. Set on creation
        uploadUrl: '/file', // the default is not used

        // Enable the XMLHttpRequest.withCredentials property.
        withCredentials: true,

        // Headers sent along with the XMLHttpRequest to the upload server.
        headers: {
            'X-CSRF-TOKEN': token
        }
    },
    link: {
        addTargetToExternalLinks: true,
        defaultProtocol: 'https://',
        decorators: {
            toggleDownloadable: {
                mode: 'manual',
                label: 'Downloadable',
                attributes: {
                    download: 'file'
                }
            }
        }
    },
    table: {
        contentToolbar: ['tableColumn', 'tableRow', 'mergeTableCells', 'tableProperties', 'tableCellProperties']
    }
};

export function CreateImageCkEditor (uploadUrl, element, callback, options = {}) {
    editorConfig.simpleUpload.uploadUrl = uploadUrl

    let config = editorConfig;
    if (options.emailSafe) {
        // A mail can only show images embedded in the mail itself, so only uploaded inline images are offered
        const removedPlugins = [AutoImage, ImageBlock, ImageInsertViaUrl, ImageStyle];
        config = {
            ...editorConfig,
            plugins: editorConfig.plugins.filter(plugin => !removedPlugins.includes(plugin)),
            // As plugins the post-fixers are in place before the stored template is loaded
            extraPlugins: [
                limitImagesToOriginalSize,
                function (editor) { removeExternalImages(editor, options.imageUrlPrefix); }
            ],
            image: {
                toolbar: ['imageTextAlternative'],
                // The mail is sent with fixed sizes, so a resize must be stored in px (the default is %)
                resizeUnit: 'px'
            }
        };
    }

    ClassicEditor.create(element, config).then( editor => {
        if (options.emailSafe && options.maxUploadBytes) {
            rejectTooLargeUploads(editor, options.maxUploadBytes, options.maxUploadBytesMessage);
        }
        callback(editor);
    }).catch( error => {
        toastService.error(error);
        console.log(error);
    });

}

// A resized image is never larger than the file itself, the same rule the mail is sent by
function limitImagesToOriginalSize (editor) {
    editor.model.document.registerPostFixer(writer => {
        let changed = false;
        for (const { item } of writer.createRangeIn(editor.model.document.getRoot())) {
            if (!item.is('element', 'imageInline')) {
                continue;
            }

            const naturalWidth = parseFloat(item.getAttribute('width'));
            const resizedWidth = parseFloat(item.getAttribute('resizedWidth'));
            if (naturalWidth && resizedWidth > naturalWidth) {
                writer.removeAttribute('resizedWidth', item);
                writer.removeAttribute('resizedHeight', item);
                changed = true;
            }
        }
        return changed;
    });
}

// The server's multipart limit rejects a large file before the upload endpoint can answer with a readable message
function rejectTooLargeUploads (editor, maxBytes, message) {
    const fileRepository = editor.plugins.get('FileRepository');
    const createUploadAdapter = fileRepository.createUploadAdapter;
    fileRepository.createUploadAdapter = loader => {
        const adapter = createUploadAdapter(loader);
        return {
            upload: () => loader.file.then(file => file.size > maxBytes ? Promise.reject(message) : adapter.upload()),
            abort: () => adapter.abort()
        };
    };
}

// Images from other sites are blocked by mail clients; only uploaded images can be embedded in the mail
function removeExternalImages (editor, uploadedUrlPrefix) {
    let warningPending = false;
    editor.model.document.registerPostFixer(writer => {
        const external = [];
        for (const { item } of writer.createRangeIn(editor.model.document.getRoot())) {
            if (item.is('element', 'imageInline')
                && !item.hasAttribute('uploadId')
                && !String(item.getAttribute('src') ?? '').startsWith(uploadedUrlPrefix)) {
                external.push(item);
            }
        }
        external.forEach(item => writer.remove(item));

        // Only the user's own changes are undoable; loading a stored template must not raise an alert per template
        if (external.length > 0 && writer.batch.isUndoable && !warningPending) {
            warningPending = true;
            // Deferred, as the warning is a blocking alert and must not run in the middle of a model change
            setTimeout(() => {
                warningPending = false;
                editor.plugins.get('Notification').showWarning('Billeder fra andre adresser kan ikke bruges i mails. Gem billedet på computeren og upload det.');
            });
        }
        return external.length > 0;
    });
}
