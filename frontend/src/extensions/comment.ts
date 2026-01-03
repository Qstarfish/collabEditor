import { Mark, mergeAttributes } from '@tiptap/core'

export interface CommentOptions {
  HTMLAttributes: Record<string, any>
}

declare module '@tiptap/core' {
  interface Commands<ReturnType> {
    comment: {
      setComment: (threadId: string) => ReturnType
      unsetComment: (threadId: string) => ReturnType
    }
  }
}

export const Comment = Mark.create<CommentOptions>({
  name: 'comment',

  addOptions() {
    return {
      HTMLAttributes: {
        class: 'comment-highlight'
      },
    }
  },

  addAttributes() {
    return {
      threadId: {
        default: null,
        parseHTML: element => element.getAttribute('data-thread-id'),
        renderHTML: attributes => {
          return {
            'data-thread-id': attributes.threadId,
          }
        },
      },
    }
  },

  parseHTML() {
    return [
      {
        tag: 'span[data-thread-id]',
      },
    ]
  },

  renderHTML({ HTMLAttributes }) {
    return ['span', mergeAttributes(this.options.HTMLAttributes, HTMLAttributes), 0]
  },

  addCommands() {
    return {
      setComment:
        (threadId) =>
        ({ commands }) => {
          return commands.setMark(this.name, { threadId })
        },
      unsetComment:
        (threadId) =>
        ({ tr, state, dispatch }) => {
          if (!threadId) {
             return false
          }
          
          const { doc } = state
          let hasChange = false
          
          doc.descendants((node, pos) => {
            if (!node.isText) return
            
            const commentMark = node.marks.find(
              mark => mark.type.name === this.name && mark.attrs.threadId === threadId
            )
            
            if (commentMark) {
              if (dispatch) {
                tr.removeMark(pos, pos + node.nodeSize, commentMark)
              }
              hasChange = true
            }
          })
          
          return hasChange
        },
    }
  },
})
