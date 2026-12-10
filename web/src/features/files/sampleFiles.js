const images = `${import.meta.env.BASE_URL}images`

export const folders = [
  { path: '', name: '全部文件' },
  { path: 'work', name: '工作资料', modified: '2026-12-04' },
  { path: 'work/projects', name: '项目资料', modified: '2026-12-02' },
  { path: 'photos', name: '照片', modified: '2026-11-29' },
  { path: 'archive', name: '归档', modified: '2026-11-18' },
]

export const files = [
  {
    name: '文件整理说明.md',
    folder: '',
    kind: 'markdown',
    size: '3.2 KB',
    modified: '2026-12-04',
  },
  {
    name: '阅读清单.txt',
    folder: '',
    kind: 'text',
    size: '1.6 KB',
    modified: '2026-11-24',
  },
  {
    name: '项目需求.pdf',
    folder: 'work',
    kind: 'pdf',
    size: '780 KB',
    modified: '2026-12-03',
  },
  {
    name: '会议纪要.md',
    folder: 'work',
    kind: 'markdown',
    size: '5.4 KB',
    modified: '2026-12-01',
  },
  {
    name: '项目结构.md',
    folder: 'work/projects',
    kind: 'markdown',
    size: '6.8 KB',
    modified: '2026-12-02',
  },
  {
    name: 'mountain-lake.jpg',
    folder: 'photos',
    kind: 'image',
    size: '313 KB',
    modified: '2026-11-29',
    src: `${images}/mountain-lake.jpg`,
    alt: '山峰和湖边小屋倒映在水面上',
  },
  {
    name: 'forest.jpg',
    folder: 'photos',
    kind: 'image',
    size: '145 KB',
    modified: '2026-11-25',
    src: `${images}/forest.jpg`,
    alt: '阳光照进树林',
  },
]
