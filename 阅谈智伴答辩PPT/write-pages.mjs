export default async ({ slidep }) => {
  const deck = await slidep.open('阅谈智伴答辩PPT.pptx');
  const names = ['07.slide', '08.slide'];
  for (const name of names) {
    const { pageIndex, slideCount } = await deck.page.append({ dslFile: 'slides/' + name });
    console.log(JSON.stringify({ source: name, pageIndex, slideCount }));
  }
  return { written: names.length };
};
